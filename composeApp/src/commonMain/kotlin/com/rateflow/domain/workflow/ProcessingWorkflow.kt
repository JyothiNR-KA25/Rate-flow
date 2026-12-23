package com.rateflow.domain.workflow

import com.rateflow.data.repository.IncomingNotificationRecord
import com.rateflow.data.repository.PersistenceEvent
import com.rateflow.data.repository.ProcessingDetailsRecord
import com.rateflow.data.repository.RateFlowRepository
import com.rateflow.domain.calculator.CalculationEngine
import com.rateflow.domain.calculator.DeterministicCalculationEngine
import com.rateflow.domain.format.formatEpochDate
import com.rateflow.domain.format.formatEpochTime
import com.rateflow.domain.format.formatDecimalForMessage
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.CalculationResult
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.ParseResult
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.RawNotification
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.model.ValidationResult
import com.rateflow.domain.parser.DeterministicRateParser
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
    RULE_MATCHING,
    EXTRACTION,
    MANUAL_CORRECTION,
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
    val manualFtsOverride: com.rateflow.domain.model.FixedDecimal? = null,
    val manualGsRateOverride: com.rateflow.domain.model.FixedDecimal? = null,
    val calculationInputField: CalculationInputField = CalculationInputField.FTS,
    val ftsLabels: List<String> = listOf("FTS"),
    val gsRateLabels: List<String> = listOf("G/S Rate"),
    val useGroupingSeparators: Boolean = true,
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
    private val automationRuleMatcher: AutomationRuleMatcher = AutomationRuleMatcher(),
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

        val automationRules = repository.getAutomationRules()
        val automationSelection = automationRules.takeIf { it.isNotEmpty() }?.let { rules ->
            automationRuleMatcher.select(rules, input.conversationId, normalizedContent)
        }
        if (automationSelection != null && automationSelection.selectedRule == null) {
            stages += WorkflowStageResult(
                ProcessingStage.RULE_MATCHING,
                false,
                automationSelection.issues.joinToString(" ") { it.message },
            )
            val fallbackParser = DeterministicRateParser(input.ftsLabels, input.gsRateLabels)
            val fallbackParseResult = applyTransactionIdentification(
                parseResult = fallbackParser.parse(normalizedContent),
                method = TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT,
                sourceDefault = input.sourceDefaultTransactionType,
                manualOverride = input.manualTransactionOverride,
            )
            val ruleValidation = ValidationResult(automationSelection.issues)
            persist(
                notificationId = notificationId,
                parsedRateId = idGenerator.create("parsed-rate"),
                parseResult = fallbackParseResult,
                validationId = idGenerator.create("validation"),
                validation = ruleValidation,
                timestamp = input.receivedAtEpochMillis,
                stages = stages,
            )
            return WorkflowResult(
                disposition = WorkflowDisposition.INCOMPLETE,
                approvalStatus = ApprovalStatus.NEEDS_MANUAL_REVIEW,
                parseResult = fallbackParseResult,
                validationResult = ruleValidation,
                calculationResult = null,
                generatedMessage = null,
                generatedMessageId = null,
                issues = ruleValidation.issues,
                stages = stages,
            )
        }
        val automationRule = automationSelection?.selectedRule
        stages += success(
            ProcessingStage.RULE_MATCHING,
            automationRule?.let { "Matched automation rule ${it.name} v${it.version}." }
                ?: "No automation rules configured; using global processing configuration.",
        )

        val parsingContent = automationRule?.stripTokens.orEmpty().fold(normalizedContent) { value, token ->
            if (token.isBlank()) value else value.replace(token, "", ignoreCase = true)
        }
        val parser: RateParser = DeterministicRateParser(
            ftsLabels = automationRule?.ftsLabels ?: input.ftsLabels,
            gsRateLabels = automationRule?.gsRateLabels ?: input.gsRateLabels,
        )
        val calculationInputField = automationRule?.calculationInputField ?: input.calculationInputField
        val parsedNotification = parser.parse(parsingContent)
        val parseResult = applyManualFieldCorrections(
            parsedNotification,
            input.manualFtsOverride,
            input.manualGsRateOverride,
        )
        if (input.manualFtsOverride != null || input.manualGsRateOverride != null) {
            stages += success(
                ProcessingStage.MANUAL_CORRECTION,
                "User-supplied extracted values replaced notification-derived values for this processing attempt.",
            )
        }
        val parseResultWithSide = applyTransactionIdentification(
            parseResult = parseResult,
            method = automationRule?.transactionIdentificationMethod
                ?: TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT,
            sourceDefault = input.sourceDefaultTransactionType,
            manualOverride = input.manualTransactionOverride,
        )
        stages += WorkflowStageResult(
            ProcessingStage.EXTRACTION,
            parseResultWithSide.fts != null &&
                (calculationInputField == CalculationInputField.FTS || parseResultWithSide.gsRate != null),
            if (
                parseResultWithSide.fts != null &&
                (calculationInputField == CalculationInputField.FTS || parseResultWithSide.gsRate != null)
            ) {
                "Required rate fields extracted."
            } else {
                "Required fields are incomplete."
            },
        )
        stages += WorkflowStageResult(
            ProcessingStage.TRANSACTION_IDENTIFICATION,
            parseResultWithSide.transactionType in setOf(TransactionType.BUY, TransactionType.SELL),
            "Transaction classification: ${parseResultWithSide.transactionType.name}.",
        )

        val rule = automationRule?.let { repository.getCalculationRule(it.calculationRuleId) }
            ?: repository.getActiveCalculationRule(parseResultWithSide.transactionType)
        val template = automationRule?.let { repository.getTemplate(it.templateId) }
            ?: repository.getActiveTemplate(parseResultWithSide.transactionType)
        val activeDestinations = repository.getDestinationConversations().filter { it.isActive }
        val destinationIssues = mutableListOf<ProcessingIssue>()
        val boundDestination = automationRule?.destinationConversationId?.let { repository.getDestinationConversation(it) }
        val resolvedDestination = when {
            automationRule?.destinationConversationId != null && boundDestination?.isActive == true -> boundDestination
            automationRule?.destinationConversationId != null -> {
                destinationIssues += ProcessingIssue(
                    "DESTINATION_NOT_CONFIGURED",
                    "The destination bound to the matched automation rule is unavailable or inactive.",
                )
                null
            }
            activeDestinations.size == 1 -> activeDestinations.single()
            activeDestinations.isEmpty() -> {
                destinationIssues += ProcessingIssue(
                    "DESTINATION_NOT_CONFIGURED",
                    "No active destination conversation is configured.",
                )
                null
            }
            else -> null
        }
        val destinationSelectionRequired = resolvedDestination == null && destinationIssues.isEmpty()
        if (!input.isDemonstration && (rule?.isDemonstration == true || template?.isDemonstration == true)) {
            val productionDisabled = ValidationResult(
                listOf(
                    ProcessingIssue(
                        "PRODUCTION_RULES_DISABLED",
                        "The selected calculation rule or template is unavailable for processing.",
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
        val selectedInputValue = when (calculationInputField) {
            CalculationInputField.FTS -> parseResultWithSide.fts
            CalculationInputField.GS_RATE -> parseResultWithSide.gsRate
        }
        val configurationIssues = buildList {
            if (rule != null && (!rule.isActive || rule.transactionType != parseResultWithSide.transactionType)) {
                add(ProcessingIssue("CALCULATION_RULE_CONFLICT", "Bound calculation rule is inactive or does not match the transaction side."))
            }
            if (template != null && (!template.isActive || template.transactionType != parseResultWithSide.transactionType)) {
                add(ProcessingIssue("TEMPLATE_CONFLICT", "Bound template is inactive or does not match the transaction side."))
            }
            val minimum = automationRule?.minimumInputValue
            val maximum = automationRule?.maximumInputValue
            if (minimum != null && maximum != null && minimum > maximum) {
                add(ProcessingIssue("AUTOMATION_RULE_BOUNDS_INVALID", "Automation rule minimum value is greater than its maximum value."))
            } else if (selectedInputValue != null &&
                ((minimum != null && selectedInputValue < minimum) || (maximum != null && selectedInputValue > maximum))
            ) {
                add(ProcessingIssue("CALCULATION_INPUT_OUT_OF_BOUNDS", "Calculation input is outside the configured automation-rule bounds."))
            }
        }
        val validationBase = validator.validate(parseResultWithSide, rule != null, template != null, calculationInputField)
        val validation = ValidationResult(
            (validationBase.issues + destinationIssues + configurationIssues).distinctBy { it.code },
        )
        stages += WorkflowStageResult(
            ProcessingStage.VALIDATION,
            validation.isValid,
            when {
                !validation.isValid -> "Validation stopped processing."
                destinationSelectionRequired -> "Extracted data is valid; destination selection is required during review."
                else -> "Extracted data is valid."
            },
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
            inputField = calculationInputField,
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
            parseResultWithSide.fts?.let { put("fts", formatDecimalForMessage(it, input.useGroupingSeparators)) }
            parseResultWithSide.gsRate?.let { put("gs_rate", formatDecimalForMessage(it, input.useGroupingSeparators)) }
            put("adjusted_rate", formatDecimalForMessage(calculation.value, input.useGroupingSeparators))
            put("date", formatEpochDate(input.receivedAtEpochMillis))
            put("time", formatEpochTime(input.receivedAtEpochMillis))
            input.conversationDisplayName?.takeIf { it.isNotBlank() }?.let { put("source_name", it) }
            when (parseResultWithSide.transactionType) {
                TransactionType.BUY -> put("buy_rate", formatDecimalForMessage(calculation.value, input.useGroupingSeparators))
                TransactionType.SELL -> put("sell_rate", formatDecimalForMessage(calculation.value, input.useGroupingSeparators))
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
        val initialApprovalStatus = if (destinationSelectionRequired) {
            ApprovalStatus.NEEDS_MANUAL_REVIEW
        } else {
            ApprovalStatus.PENDING_APPROVAL
        }
        val isDemonstrationRecord = input.isDemonstration || rule.isDemonstration || template.isDemonstration
        stages += success(ProcessingStage.PERSISTENCE, "Processing details saved locally.")
        stages += success(
            ProcessingStage.APPROVAL_QUEUE,
            if (destinationSelectionRequired) {
                "Generated message requires destination selection and explicit approval."
            } else {
                "Generated message requires explicit approval."
            },
        )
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
            approvalStatus = initialApprovalStatus,
            destinationConversationId = resolvedDestination?.id,
        )
        return WorkflowResult(
            WorkflowDisposition.QUEUED_FOR_APPROVAL,
            initialApprovalStatus,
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
            "AUTOMATION_RULE_CONFLICT",
            "AUTOMATION_RULE_NOT_MATCHED",
            "AUTOMATION_RULE_REGEX_INVALID",
            "MANUAL_TRANSACTION_REQUIRED",
            "SOURCE_DEFAULT_UNAVAILABLE",
            "CALCULATION_RULE_CONFLICT",
            "TEMPLATE_CONFLICT",
            "MISSING_CALCULATION_INPUT",
            "DESTINATION_AMBIGUOUS",
        )
        return validation.issues.any { issue -> issue.code in manualReviewCodes }
    }

    private fun applyTransactionIdentification(
        parseResult: ParseResult,
        method: TransactionIdentificationMethod,
        sourceDefault: TransactionType?,
        manualOverride: TransactionType?,
    ): ParseResult = when (method) {
        TransactionIdentificationMethod.KEYWORD -> applySourceDefaultSide(
            parseResult = parseResult,
            sourceDefault = null,
            manualOverride = manualOverride,
        )
        TransactionIdentificationMethod.SOURCE_DEFAULT -> {
            val validDefault = sourceDefault?.takeIf { it in setOf(TransactionType.BUY, TransactionType.SELL) }
            if (validDefault == null && manualOverride == null) {
                parseResult.copy(
                    transactionType = TransactionType.UNKNOWN,
                    fields = parseResult.fields + mapOf("transaction_type" to TransactionType.UNKNOWN.name),
                    issues = (parseResult.issues + ProcessingIssue(
                        "SOURCE_DEFAULT_UNAVAILABLE",
                        "This automation rule requires a configured source-conversation default side.",
                    )).distinctBy { it.code },
                )
            } else {
                applySourceDefaultSide(parseResult, validDefault, manualOverride)
            }
        }
        TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT -> applySourceDefaultSide(
            parseResult = parseResult,
            sourceDefault = sourceDefault,
            manualOverride = manualOverride,
        )
        TransactionIdentificationMethod.MANUAL_REQUIRED -> {
            val override = manualOverride?.takeIf { it in setOf(TransactionType.BUY, TransactionType.SELL) }
            if (override == null) {
                parseResult.copy(
                    transactionType = TransactionType.UNKNOWN,
                    fields = parseResult.fields + mapOf("transaction_type" to TransactionType.UNKNOWN.name),
                    issues = (parseResult.issues.filterNot {
                        it.code in setOf("UNKNOWN_TRANSACTION", "AMBIGUOUS_TRANSACTION")
                    } + ProcessingIssue(
                        "MANUAL_TRANSACTION_REQUIRED",
                        "This automation rule requires the user to select BUY or SELL.",
                    )).distinctBy { it.code },
                )
            } else {
                applySourceDefaultSide(parseResult, null, override)
            }
        }
    }

    private fun applyManualFieldCorrections(
        parseResult: ParseResult,
        ftsOverride: com.rateflow.domain.model.FixedDecimal?,
        gsRateOverride: com.rateflow.domain.model.FixedDecimal?,
    ): ParseResult {
        if (ftsOverride == null && gsRateOverride == null) return parseResult
        val resolvedIssues = parseResult.issues.filterNot { issue ->
            (ftsOverride != null && issue.code in setOf("MISSING_FTS", "INVALID_FTS", "MULTIPLE_FTS")) ||
                (gsRateOverride != null && issue.code in setOf("MISSING_GS_RATE", "INVALID_GS_RATE", "MULTIPLE_GS_RATE")) ||
                issue.code in setOf("EMPTY_CONTENT", "INCOMPLETE_CONTENT")
        }
        return parseResult.copy(
            fts = ftsOverride ?: parseResult.fts,
            gsRate = gsRateOverride ?: parseResult.gsRate,
            fields = buildMap {
                putAll(parseResult.fields)
                ftsOverride?.let { put("fts", it.toPlainString()) }
                gsRateOverride?.let { put("gs_rate", it.toPlainString()) }
            },
            issues = resolvedIssues,
        )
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