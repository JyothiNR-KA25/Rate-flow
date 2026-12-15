package com.rateflow.domain.workflow

import com.rateflow.data.repository.IncomingNotificationRecord
import com.rateflow.data.repository.PersistenceEvent
import com.rateflow.data.repository.ProcessingDetailsRecord
import com.rateflow.data.repository.RateFlowRepository
import com.rateflow.domain.calculator.CalculationEngine
import com.rateflow.domain.calculator.DemonstrationCalculationEngine
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.CalculationResult
import com.rateflow.domain.model.ParseResult
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.RawNotification
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.model.ValidationResult
import com.rateflow.domain.parser.DemonstrationRateParser
import com.rateflow.domain.parser.RateParser
import com.rateflow.domain.template.DeterministicTemplateEngine
import com.rateflow.domain.template.TemplateEngine
import com.rateflow.domain.validator.DemonstrationValidator

fun interface IdGenerator {
    fun create(prefix: String): String
}

class SequenceIdGenerator : IdGenerator {
    private var sequence = 0L

    override fun create(prefix: String): String {
        sequence += 1
        return "$prefix-$sequence"
    }
}

enum class WorkflowDisposition {
    QUEUED_FOR_APPROVAL,
    INCOMPLETE,
    IGNORED,
    DUPLICATE,
    PROCESSING_FAILED,
    PRODUCTION_RULES_DISABLED,
}

enum class ProcessingStage {
    SOURCE_VERIFICATION,
    CONVERSATION_FILTER,
    NORMALIZATION,
    DUPLICATE_CHECK,
    EXTRACTION,
    TRANSACTION_IDENTIFICATION,
    VALIDATION,
    CALCULATION,
    MESSAGE_GENERATION,
    PERSISTENCE,
    APPROVAL_QUEUE,
}

data class WorkflowStageResult(
    val stage: ProcessingStage,
    val succeeded: Boolean,
    val detail: String,
)

data class WorkflowInput(
    val packageName: String,
    val conversationId: String?,
    val conversationDisplayName: String?,
    val content: String,
    val receivedAtEpochMillis: Long,
    val isDemonstration: Boolean,
    val isManualInput: Boolean,
    val retainRawContent: Boolean = false,
    val sourceNotificationKey: String? = null,
)

data class WorkflowResult(
    val disposition: WorkflowDisposition,
    val approvalStatus: ApprovalStatus?,
    val parseResult: ParseResult?,
    val validationResult: ValidationResult?,
    val calculationResult: CalculationResult?,
    val generatedMessage: String?,
    val generatedMessageId: String?,
    val issues: List<ProcessingIssue>,
    val stages: List<WorkflowStageResult>,
)

class ProcessingWorkflow(
    private val repository: RateFlowRepository,
    private val idGenerator: IdGenerator,
    private val parser: RateParser = DemonstrationRateParser(),
    private val calculator: CalculationEngine = DemonstrationCalculationEngine(),
    private val templateEngine: TemplateEngine = DeterministicTemplateEngine(),
    private val notificationNormalizer: NotificationNormalizer = NotificationNormalizer(),
    private val productionRulesEnabled: Boolean = false,
) {
    suspend fun process(input: WorkflowInput): WorkflowResult {
        val stages = mutableListOf<WorkflowStageResult>()
        if (!input.isDemonstration && !productionRulesEnabled) {
            val issue = ProcessingIssue(
                "PRODUCTION_RULES_DISABLED",
                "Production processing is disabled until client-approved rules are configured.",
            )
            return terminalResult(WorkflowDisposition.PRODUCTION_RULES_DISABLED, issue, stages)
        }

        val normalizedContent = if (input.isManualInput) {
            stages += success(ProcessingStage.SOURCE_VERIFICATION, "Manual test input is isolated from notifications.")
            stages += success(ProcessingStage.NORMALIZATION, "Manual input normalized locally.")
            input.content.replace("\r\n", "\n").trim()
        } else {
            val normalized = notificationNormalizer.normalize(
                RawNotification(
                    packageName = input.packageName,
                    notificationKey = idGenerator.create("notification-key"),
                    title = input.conversationDisplayName,
                    text = input.content,
                    conversationTitle = input.conversationDisplayName,
                    timestampEpochMillis = input.receivedAtEpochMillis,
                ),
            )
            if (!normalized.isSupportedSource || (!normalized.isIdentityReliable && input.conversationId == null)) {
                val issue = normalized.issues.firstOrNull { it.code != "MISSING_CONTENT" }
                    ?: ProcessingIssue("UNSUPPORTED_SOURCE", "Notification cannot be processed safely.")
                return terminalResult(WorkflowDisposition.IGNORED, issue, stages)
            }
            stages += success(ProcessingStage.SOURCE_VERIFICATION, "Supported WhatsApp package verified.")
            stages += success(ProcessingStage.NORMALIZATION, "Available notification content normalized.")
            normalized.content
        }

        if (input.isManualInput) {
            stages += success(ProcessingStage.CONVERSATION_FILTER, "Manual test input bypasses notification allowlisting.")
        } else {
            val allowlist = ConversationAllowlist(repository.getConversations())
            if (!allowlist.isAllowed(input.conversationId)) {
                return terminalResult(
                    WorkflowDisposition.IGNORED,
                    ProcessingIssue("CONVERSATION_NOT_MONITORED", "Conversation is not explicitly enabled."),
                    stages,
                )
            }
            stages += success(ProcessingStage.CONVERSATION_FILTER, "Conversation is explicitly monitored.")
        }

        val fingerprint = NotificationFingerprint.create(
            packageName = input.packageName,
            conversationKey = input.conversationId ?: input.conversationDisplayName.orEmpty(),
            content = if (input.sourceNotificationKey == null) {
                normalizedContent
            } else {
                "$normalizedContent|${input.sourceNotificationKey}"
            },
            timestampEpochMillis = if (input.sourceNotificationKey == null) input.receivedAtEpochMillis else 0L,
        )
        val notificationId = idGenerator.create("notification")
        val inserted = repository.insertIncomingNotification(
            IncomingNotificationRecord(
                id = notificationId,
                fingerprint = fingerprint,
                conversationId = input.conversationId,
                packageName = input.packageName,
                receivedAtEpochMillis = input.receivedAtEpochMillis,
                contentRetained = normalizedContent.takeIf { input.retainRawContent },
                isDemonstration = input.isDemonstration,
            ),
        )
        if (!inserted) {
            return terminalResult(
                WorkflowDisposition.DUPLICATE,
                ProcessingIssue("DUPLICATE_NOTIFICATION", "This notification was already processed."),
                stages,
            )
        }
        stages += success(ProcessingStage.DUPLICATE_CHECK, "Notification fingerprint is new.")

        val parseResult = parser.parse(normalizedContent)
        stages += WorkflowStageResult(
            ProcessingStage.EXTRACTION,
            parseResult.fts != null && parseResult.gsRate != null,
            if (parseResult.fts != null && parseResult.gsRate != null) "Required rate fields extracted." else "Required fields are incomplete.",
        )
        stages += WorkflowStageResult(
            ProcessingStage.TRANSACTION_IDENTIFICATION,
            parseResult.transactionType in setOf(TransactionType.BUY, TransactionType.SELL),
            "Transaction classification: ${parseResult.transactionType.name}.",
        )

        val rule = repository.getActiveCalculationRule(parseResult.transactionType)
        val template = repository.getActiveTemplate(parseResult.transactionType)
        val validator = DemonstrationValidator(rule?.decimalPrecision ?: 2)
        val validation = validator.validate(parseResult, rule != null, template != null)
        stages += WorkflowStageResult(
            ProcessingStage.VALIDATION,
            validation.isValid,
            if (validation.isValid) "Extracted data is valid." else "Validation stopped processing.",
        )

        val parsedRateId = idGenerator.create("parsed-rate")
        val validationId = idGenerator.create("validation")
        if (!validation.isValid || rule == null || template == null || parseResult.gsRate == null) {
            persist(
                notificationId,
                parsedRateId,
                parseResult,
                validationId,
                validation,
                input.receivedAtEpochMillis,
                stages,
            )
            return WorkflowResult(
                disposition = WorkflowDisposition.INCOMPLETE,
                approvalStatus = ApprovalStatus.INCOMPLETE,
                parseResult = parseResult,
                validationResult = validation,
                calculationResult = null,
                generatedMessage = null,
                generatedMessageId = null,
                issues = validation.issues,
                stages = stages,
            )
        }

        val calculation = calculator.calculate(
            parseResult.transactionType,
            parseResult.gsRate,
            rule.adjustment,
            rule.decimalPrecision,
        )
        stages += success(ProcessingStage.CALCULATION, "Demonstration calculation completed with fixed-point arithmetic.")

        val rendered = templateEngine.render(
            template,
            parseResult.fields + mapOf(
                "adjusted_rate" to calculation.value.toPlainString(),
                "date" to input.receivedAtEpochMillis.toString(),
                "time" to input.receivedAtEpochMillis.toString(),
            ),
        )
        if (!rendered.isValid || rendered.content == null) {
            val failedValidation = ValidationResult(validation.issues + rendered.issues)
            stages += WorkflowStageResult(ProcessingStage.MESSAGE_GENERATION, false, "Template rendering failed.")
            persist(
                notificationId,
                parsedRateId,
                parseResult,
                validationId,
                failedValidation,
                input.receivedAtEpochMillis,
                stages,
                rule,
                idGenerator.create("calculation"),
                calculation,
                template,
            )
            return WorkflowResult(
                WorkflowDisposition.PROCESSING_FAILED,
                ApprovalStatus.PROCESSING_FAILED,
                parseResult,
                failedValidation,
                calculation,
                null,
                null,
                failedValidation.issues,
                stages,
            )
        }
        stages += success(ProcessingStage.MESSAGE_GENERATION, "A new message was generated from structured values.")

        val calculationId = idGenerator.create("calculation")
        val generatedMessageId = idGenerator.create("generated-message")
        val approvalId = idGenerator.create("approval")
        stages += success(ProcessingStage.PERSISTENCE, "Processing details saved locally.")
        stages += success(ProcessingStage.APPROVAL_QUEUE, "Generated message requires explicit approval.")
        persist(
            notificationId,
            parsedRateId,
            parseResult,
            validationId,
            validation,
            input.receivedAtEpochMillis,
            stages,
            rule,
            calculationId,
            calculation,
            template,
            generatedMessageId,
            rendered.content,
            approvalId,
            ApprovalStatus.PENDING_APPROVAL,
        )
        return WorkflowResult(
            WorkflowDisposition.QUEUED_FOR_APPROVAL,
            ApprovalStatus.PENDING_APPROVAL,
            parseResult,
            validation,
            calculation,
            rendered.content,
            generatedMessageId,
            emptyList(),
            stages,
        )
    }

    private suspend fun persist(
        notificationId: String,
        parsedRateId: String,
        parseResult: ParseResult,
        validationId: String,
        validation: ValidationResult,
        timestamp: Long,
        stages: List<WorkflowStageResult>,
        rule: com.rateflow.domain.model.CalculationRuleDefinition? = null,
        calculationId: String? = null,
        calculation: CalculationResult? = null,
        template: com.rateflow.domain.model.MessageTemplate? = null,
        generatedMessageId: String? = null,
        generatedMessage: String? = null,
        approvalId: String? = null,
        approvalStatus: ApprovalStatus? = null,
    ) {
        repository.saveProcessingDetails(
            ProcessingDetailsRecord(
                notificationId = notificationId,
                parsedRateId = parsedRateId,
                parseResult = parseResult,
                validationId = validationId,
                validationResult = validation,
                processedAtEpochMillis = timestamp,
                calculationRule = rule,
                calculationResultId = calculationId,
                calculationResult = calculation,
                template = template,
                generatedMessageId = generatedMessageId,
                generatedMessage = generatedMessage,
                approvalId = approvalId,
                approvalStatus = approvalStatus,
                events = stages.map { stage ->
                    PersistenceEvent(
                        id = idGenerator.create("event"),
                        stage = stage.stage.name,
                        status = if (stage.succeeded) "SUCCEEDED" else "FAILED",
                        detail = stage.detail,
                        occurredAtEpochMillis = timestamp,
                    )
                },
                errors = validation.issues,
            ),
        )
    }

    private fun terminalResult(
        disposition: WorkflowDisposition,
        issue: ProcessingIssue,
        stages: List<WorkflowStageResult>,
    ): WorkflowResult = WorkflowResult(
        disposition = disposition,
        approvalStatus = null,
        parseResult = null,
        validationResult = null,
        calculationResult = null,
        generatedMessage = null,
        generatedMessageId = null,
        issues = listOf(issue),
        stages = stages,
    )

    private fun success(stage: ProcessingStage, detail: String) = WorkflowStageResult(stage, true, detail)
}