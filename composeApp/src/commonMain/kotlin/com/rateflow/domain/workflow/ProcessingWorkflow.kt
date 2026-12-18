package com.rateflow.domain.workflow

import com.rateflow.data.repository.IncomingNotificationRecord
import com.rateflow.data.repository.PersistenceEvent
import com.rateflow.data.repository.ProcessingDetailsRecord
import com.rateflow.data.repository.RateFlowRepository
import com.rateflow.domain.calculator.CalculationEngine
import com.rateflow.domain.calculator.DeterministicCalculationEngine
import com.rateflow.domain.format.formatEpochDate
import com.rateflow.domain.format.formatEpochTime
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.CalculationResult
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.ParseResult
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.RawNotification
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.model.ValidationResult
import com.rateflow.domain.parser.DemonstrationRateParser
import com.rateflow.domain.parser.RateParser
import com.rateflow.domain.template.DeterministicTemplateEngine
import com.rateflow.domain.template.TemplateEngine
import com.rateflow.domain.validator.DeterministicValidator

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
    val sourceDefaultTransactionType: TransactionType? = null,
    val manualTransactionOverride: TransactionType? = null,
    val calculationInputField: CalculationInputField = CalculationInputField.FTS,
    val ftsLabels: List<String> = listOf("FTS"),
    val gsRateLabels: List<String> = listOf("G/S Rate"),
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
    private val calculator: CalculationEngine = DeterministicCalculationEngine(),
    private val templateEngine: TemplateEngine = DeterministicTemplateEngine(),
    private val notificationNormalizer: NotificationNormalizer = NotificationNormalizer(),
) {
    suspend fun process(input: WorkflowInput): WorkflowResult {
        val stages = mutableListOf<WorkflowStageResult>()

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

        val parser: RateParser = DemonstrationRateParser(
            ftsLabels = input.ftsLabels,
            gsRateLabels = input.gsRateLabels,
        )
        val parseResult = parser.parse(normalizedContent)
        val parseResultWithSide = applySourceDefaultSide(
            parseResult = parseResult,
            sourceDefault = input.sourceDefaultTransactionType,
            manualOverride = input.manualTransactionOverride,
        )
        stages += WorkflowStageResult(
            ProcessingStage.EXTRACTION,
            parseResultWithSide.fts != null && parseResultWithSide.gsRate != null,
            if (parseResultWithSide.fts != null && parseResultWithSide.gsRate != null) "Required rate fields extracted." else "Required fields are incomplete.",
        )
        stages += WorkflowStageResult(
            ProcessingStage.TRANSACTION_IDENTIFICATION,
            parseResultWithSide.transactionType in setOf(TransactionType.BUY, TransactionType.SELL),
            "Transaction classification: ${parseResultWithSide.transactionType.name}.",
        )

        val rule = repository.getActiveCalculationRule(parseResultWithSide.transactionType)
        val template = repository.getActiveTemplate(parseResultWithSide.transactionType)
        val activeDestinations = repository.getDestinationConversations().filter { it.isActive }
        val destinationIssues = mutableListOf<ProcessingIssue>()
        val resolvedDestination = when (activeDestinations.size) {
            1 -> activeDestinations.single()
            0 -> {
                destinationIssues += ProcessingIssue(
                    "DESTINATION_NOT_CONFIGURED",
                    "No active destination conversation is configured.",
                )
                null
            }
            else -> {
                destinationIssues += ProcessingIssue(
                    "DESTINATION_AMBIGUOUS",
                    "Multiple active destinations are configured. Select one destination before processing.",
                )
                null
            }
        }
        if (!input.isDemonstration && (rule?.isDemonstration == true || template?.isDemonstration == true)) {
            val productionDisabled = ValidationResult(
                listOf(
                    ProcessingIssue(
                        "PRODUCTION_RULES_DISABLED",
                        "Only demonstration rules/templates are active for this transaction type.",
                    ),
                ),
            )
            persist(
                notificationId = notificationId,
                parsedRateId = idGenerator.create("parsed-rate"),
                parseResult = parseResultWithSide,
                validationId = idGenerator.create("validation"),
                validation = productionDisabled,
                timestamp = input.receivedAtEpochMillis,
                stages = stages,
            )
            return WorkflowResult(
                disposition = WorkflowDisposition.PRODUCTION_RULES_DISABLED,
                approvalStatus = ApprovalStatus.INCOMPLETE,
                parseResult = parseResultWithSide,
                validationResult = productionDisabled,
                calculationResult = null,
                generatedMessage = null,
                generatedMessageId = null,
                issues = productionDisabled.issues,
                stages = stages,
            )
        }
        val validator = DeterministicValidator(rule?.decimalPrecision ?: 2)
        val selectedInputValue = when (input.calculationInputField) {
            CalculationInputField.FTS -> parseResultWithSide.fts
            CalculationInputField.GS_RATE -> parseResultWithSide.gsRate
        }
        val validationBase = validator.validate(parseResultWithSide, rule != null, template != null, input.calculationInputField)
        val validation = ValidationResult((validationBase.issues + destinationIssues).distinctBy { it.code })
        stages += WorkflowStageResult(
            ProcessingStage.VALIDATION,
            validation.isValid,
            if (validation.isValid) "Extracted data is valid." else "Validation stopped processing.",
        )

        val parsedRateId = idGenerator.create("parsed-rate")
        val validationId = idGenerator.create("validation")
        if (!validation.isValid || rule == null || template == null || selectedInputValue == null) {
            val incompleteStatus = if (requiresManualReview(validation)) {
                ApprovalStatus.NEEDS_MANUAL_REVIEW
            } else {
                ApprovalStatus.INCOMPLETE
            }
            persist(
                notificationId,
                parsedRateId,
                parseResultWithSide,
                validationId,
                validation,
                input.receivedAtEpochMillis,
                stages,
            )
            return WorkflowResult(
                disposition = WorkflowDisposition.INCOMPLETE,
                approvalStatus = incompleteStatus,
                parseResult = parseResultWithSide,
                validationResult = validation,
                calculationResult = null,
                generatedMessage = null,
                generatedMessageId = null,
                issues = validation.issues,
                stages = stages,
            )
        }

        val calculation = calculator.calculate(
            inputField = input.calculationInputField,
            parseResultWithSide.transactionType,
            selectedInputValue,
            rule.adjustment,
            rule.decimalPrecision,
            rule.roundingMode,
            rule.name,
            rule.version,
            rule.isDemonstration,
        )
        stages += success(ProcessingStage.CALCULATION, "Calculation completed with fixed-point arithmetic.")

        val templateValues = parseResultWithSide.fields.toMutableMap().apply {
            put("transaction_type", parseResultWithSide.transactionType.name)
            put("adjusted_rate", calculation.value.toPlainString())
            put("date", formatEpochDate(input.receivedAtEpochMillis))
            put("time", formatEpochTime(input.receivedAtEpochMillis))
            input.conversationDisplayName?.takeIf { it.isNotBlank() }?.let { put("source_name", it) }
            when (parseResultWithSide.transactionType) {
                TransactionType.BUY -> put("buy_rate", calculation.value.toPlainString())
                TransactionType.SELL -> put("sell_rate", calculation.value.toPlainString())
                else -> Unit
            }
        }
        val rendered = templateEngine.render(template, templateValues)
        if (!rendered.isValid || rendered.content == null) {
            val failedValidation = ValidationResult(validation.issues + rendered.issues)
            stages += WorkflowStageResult(ProcessingStage.MESSAGE_GENERATION, false, "Template rendering failed.")
            persist(
                notificationId,
                parsedRateId,
                parseResultWithSide,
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
                parseResultWithSide,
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
        val isDemonstrationRecord = input.isDemonstration || rule.isDemonstration || template.isDemonstration
        stages += success(ProcessingStage.PERSISTENCE, "Processing details saved locally.")
        stages += success(ProcessingStage.APPROVAL_QUEUE, "Generated message requires explicit approval.")
        persist(
            notificationId = notificationId,
            parsedRateId = parsedRateId,
            parseResult = parseResultWithSide,
            validationId = validationId,
            validation = validation,
            timestamp = input.receivedAtEpochMillis,
            stages = stages,
            rule = rule,
            calculationId = calculationId,
            calculation = calculation,
            template = template,
            generatedMessageId = generatedMessageId,
            generatedMessage = rendered.content,
            isDemonstrationRecord = isDemonstrationRecord,
            approvalId = approvalId,
            approvalStatus = ApprovalStatus.PENDING_APPROVAL,
            destinationConversationId = resolvedDestination?.id,
        )
        return WorkflowResult(
            WorkflowDisposition.QUEUED_FOR_APPROVAL,
            ApprovalStatus.PENDING_APPROVAL,
            parseResultWithSide,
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
        isDemonstrationRecord: Boolean = true,
        approvalId: String? = null,
        approvalStatus: ApprovalStatus? = null,
        destinationConversationId: String? = null,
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
                destinationConversationId = destinationConversationId,
                generatedMessageId = generatedMessageId,
                generatedMessage = generatedMessage,
                isDemonstration = isDemonstrationRecord,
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

    private fun requiresManualReview(validation: ValidationResult): Boolean {
        val manualReviewCodes = setOf(
            "UNKNOWN_TRANSACTION",
            "AMBIGUOUS_TRANSACTION",
            "INVALID_TRANSACTION",
            "TRANSACTION_SIDE_CONFLICT",
            "RULE_CONFLICT",
            "MISSING_CALCULATION_INPUT",
            "DESTINATION_AMBIGUOUS",
        )
        return validation.issues.any { issue -> issue.code in manualReviewCodes }
    }

    private fun applySourceDefaultSide(
        parseResult: ParseResult,
        sourceDefault: TransactionType?,
        manualOverride: TransactionType?,
    ): ParseResult {
        val keywordSide = parseResult.transactionType
        val sourceSide = sourceDefault?.takeIf { it == TransactionType.BUY || it == TransactionType.SELL }
        val overrideSide = manualOverride?.takeIf { it == TransactionType.BUY || it == TransactionType.SELL }

        val resolvedSide = when {
            overrideSide != null -> overrideSide
            keywordSide in setOf(TransactionType.BUY, TransactionType.SELL) && sourceSide == null -> keywordSide
            keywordSide in setOf(TransactionType.BUY, TransactionType.SELL) && sourceSide == keywordSide -> keywordSide
            keywordSide in setOf(TransactionType.BUY, TransactionType.SELL) && sourceSide != keywordSide -> TransactionType.AMBIGUOUS
            sourceSide != null -> sourceSide
            else -> keywordSide
        }

        val filteredIssues = parseResult.issues.filterNot { issue ->
            resolvedSide in setOf(TransactionType.BUY, TransactionType.SELL) &&
                issue.code in setOf("UNKNOWN_TRANSACTION", "AMBIGUOUS_TRANSACTION")
        }.toMutableList()

        if (overrideSide != null) {
            filteredIssues.removeAll { issue ->
                issue.code in setOf(
                    "UNKNOWN_TRANSACTION",
                    "AMBIGUOUS_TRANSACTION",
                    "INVALID_TRANSACTION",
                    "TRANSACTION_SIDE_CONFLICT",
                )
            }
        }

        if (keywordSide in setOf(TransactionType.BUY, TransactionType.SELL) &&
            sourceSide != null &&
            sourceSide != keywordSide
            && overrideSide == null
        ) {
            filteredIssues += ProcessingIssue(
                "TRANSACTION_SIDE_CONFLICT",
                "Message keyword side and source default side conflict. Manual review is required.",
            )
        }

        return parseResult.copy(
            transactionType = resolvedSide,
            fields = parseResult.fields + mapOf("transaction_type" to resolvedSide.name),
            issues = filteredIssues.distinctBy { it.code },
        )
    }
}