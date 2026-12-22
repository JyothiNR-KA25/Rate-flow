package com.rateflow.data.repository

import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.CalculationResult
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.ParseResult
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.model.ValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class IncomingNotificationRecord(
    val id: String,
    val fingerprint: String,
    val conversationId: String?,
    val packageName: String,
    val receivedAtEpochMillis: Long,
    val contentRetained: String?,
    val isDemonstration: Boolean,
)

data class PersistenceEvent(
    val id: String,
    val stage: String,
    val status: String,
    val detail: String?,
    val occurredAtEpochMillis: Long,
)

data class ProcessingDetailsRecord(
    val notificationId: String,
    val parsedRateId: String,
    val parseResult: ParseResult,
    val validationId: String,
    val validationResult: ValidationResult,
    val processedAtEpochMillis: Long,
    val calculationRule: CalculationRuleDefinition? = null,
    val calculationResultId: String? = null,
    val calculationResult: CalculationResult? = null,
    val template: MessageTemplate? = null,
    val destinationConversationId: String? = null,
    val generatedMessageId: String? = null,
    val generatedMessage: String? = null,
    val isDemonstration: Boolean = true,
    val approvalId: String? = null,
    val approvalStatus: ApprovalStatus? = null,
    val events: List<PersistenceEvent> = emptyList(),
    val errors: List<ProcessingIssue> = emptyList(),
)

data class ApprovalQueueItem(
    val approvalId: String,
    val generatedMessageId: String,
    val status: ApprovalStatus,
    val sourceConversation: String,
    val destinationConversationId: String?,
    val destinationLabel: String?,
    val destinationDisplayName: String?,
    val sourceContent: String?,
    val transactionType: TransactionType,
    val ftsValue: String?,
    val gsRateValue: String?,
    val calculationInputValue: String,
    val calculationFactor: String,
    val calculatedValue: String,
    val decimalPrecision: Int,
    val roundingMode: String,
    val generatedMessage: String,
    val ruleName: String,
    val templateName: String,
    val templateVersion: Int,
    val isValidationValid: Boolean,
    val validationMessages: String,
    val isDemonstration: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

data class DashboardSummary(
    val totalProcessed: Long,
    val pendingApprovals: Long,
    val approved: Long,
    val rejected: Long,
    val incomplete: Long,
)

data class ProcessingActivityItem(
    val id: String,
    val stage: String,
    val status: String,
    val detail: String?,
    val occurredAtEpochMillis: Long,
)

data class HistoryItem(
    val notificationId: String,
    val conversationId: String?,
    val packageName: String,
    val contentRetained: String?,
    val isDemonstration: Boolean,
    val sourceDefaultTransactionType: TransactionType?,
    val receivedAtEpochMillis: Long,
    val sourceConversation: String,
    val transactionType: TransactionType,
    val ftsValue: String?,
    val gsRateValue: String?,
    val originalRate: String?,
    val calculatedRate: String?,
    val status: String,
    val issueMessages: String,
)

data class NotificationReprocessContext(
    val notificationId: String,
    val conversationId: String?,
    val packageName: String,
    val contentRetained: String?,
    val isDemonstration: Boolean,
    val receivedAtEpochMillis: Long,
    val sourceConversation: String?,
    val sourceDefaultTransactionType: TransactionType?,
)

interface RateFlowRepository {
    suspend fun upsertConversation(conversation: MonitoredConversation)
    suspend fun getConversations(): List<MonitoredConversation>
    suspend fun setConversationEnabled(id: String, enabled: Boolean)
    suspend fun upsertDestinationConversation(conversation: DestinationConversation)
    suspend fun getDestinationConversations(): List<DestinationConversation>
    suspend fun setDestinationConversationEnabled(id: String, enabled: Boolean)
    suspend fun saveTemplate(template: MessageTemplate)
    suspend fun getTemplates(): List<MessageTemplate>
    suspend fun insertIncomingNotification(record: IncomingNotificationRecord): Boolean
    suspend fun isDuplicate(fingerprint: String): Boolean
    suspend fun seedDefaultConfiguration(updatedAtEpochMillis: Long)
    suspend fun getActiveCalculationRule(transactionType: TransactionType): CalculationRuleDefinition?
    suspend fun getCalculationRule(id: String): CalculationRuleDefinition?
    suspend fun getActiveTemplate(transactionType: TransactionType): MessageTemplate?
    suspend fun getTemplate(id: String): MessageTemplate?
    suspend fun getDestinationConversation(id: String): DestinationConversation?
    suspend fun saveAutomationRule(rule: AutomationRuleDefinition, updatedAtEpochMillis: Long)
    suspend fun getAutomationRules(): List<AutomationRuleDefinition>
    suspend fun deleteAutomationRule(id: String)
    suspend fun saveProcessingDetails(record: ProcessingDetailsRecord)
    suspend fun getApprovalQueue(): List<ApprovalQueueItem>
    suspend fun updateApprovalStatus(
        generatedMessageId: String,
        status: ApprovalStatus,
        rejectionReason: String?,
        updatedAtEpochMillis: Long,
    )
    suspend fun updateGeneratedMessageContent(
        generatedMessageId: String,
        generatedContent: String,
        auditEventId: String,
        updatedAtEpochMillis: Long,
    )
    suspend fun updateGeneratedMessageDestination(
        generatedMessageId: String,
        destinationConversationId: String?,
        auditEventId: String,
        updatedAtEpochMillis: Long,
    )
    suspend fun getCalculationRules(): List<CalculationRuleDefinition>
    suspend fun saveCalculationRule(rule: CalculationRuleDefinition, updatedAtEpochMillis: Long)
    suspend fun getDashboardSummary(): DashboardSummary
    suspend fun getRecentActivity(limit: Long = 20): List<ProcessingActivityItem>
    suspend fun getHistory(): List<HistoryItem>
    suspend fun getNotificationReprocessContext(notificationId: String): NotificationReprocessContext?
    suspend fun getSetting(key: String): String?
    suspend fun getSettings(): Map<String, String>
    suspend fun putSetting(key: String, value: String, updatedAtEpochMillis: Long)
    suspend fun protectExistingSensitiveData()
    suspend fun deleteNotificationsBefore(cutoffEpochMillis: Long)
    suspend fun deleteConversationAndRecords(id: String)
    suspend fun deactivateLegacyConfiguration()
    suspend fun clearLocalData()
}

class SqlDelightRateFlowRepository(
    database: RateFlowDatabase,
    private val protector: SensitiveValueProtector = PlaintextSensitiveValueProtector,
) : RateFlowRepository {
    private val queries = database.rateFlowQueries

    override suspend fun upsertConversation(conversation: MonitoredConversation) = withContext(Dispatchers.Default) {
        queries.transaction {
            queries.insertConversation(
                id = conversation.id,
                display_name = protector.protect(conversation.displayName),
                conversation_type = conversation.type.name,
                is_enabled = conversation.isEnabled.asLong(),
                default_transaction_type = conversation.defaultTransactionType?.name,
                last_observed_at = conversation.lastObservedAtEpochMillis,
            )
            queries.updateConversation(
                display_name = protector.protect(conversation.displayName),
                conversation_type = conversation.type.name,
                is_enabled = conversation.isEnabled.asLong(),
                default_transaction_type = conversation.defaultTransactionType?.name,
                last_observed_at = conversation.lastObservedAtEpochMillis,
                id = conversation.id,
            )
        }
    }

    override suspend fun getConversations(): List<MonitoredConversation> = withContext(Dispatchers.Default) {
        queries.selectConversations().executeAsList().map { row ->
            MonitoredConversation(
                id = row.id,
                displayName = protector.reveal(row.display_name),
                type = row.conversation_type.toConversationType(),
                isEnabled = row.is_enabled == 1L,
                defaultTransactionType = row.default_transaction_type.toDefaultTransactionType(),
                lastObservedAtEpochMillis = row.last_observed_at,
            )
        }
    }

    override suspend fun setConversationEnabled(id: String, enabled: Boolean) {
        withContext(Dispatchers.Default) {
            queries.setConversationEnabled(enabled.asLong(), id)
        }
    }

    override suspend fun upsertDestinationConversation(conversation: DestinationConversation) =
        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.insertDestinationConversation(
                    id = conversation.id,
                    destination_label = protector.protect(conversation.label),
                    display_name = protector.protect(conversation.displayName),
                    conversation_type = conversation.type.name,
                    is_active = conversation.isActive.asLong(),
                    last_selected_at = conversation.lastSelectedAtEpochMillis,
                )
                queries.updateDestinationConversation(
                    destination_label = protector.protect(conversation.label),
                    display_name = protector.protect(conversation.displayName),
                    conversation_type = conversation.type.name,
                    is_active = conversation.isActive.asLong(),
                    last_selected_at = conversation.lastSelectedAtEpochMillis,
                    id = conversation.id,
                )
            }
        }

    override suspend fun getDestinationConversations(): List<DestinationConversation> = withContext(Dispatchers.Default) {
        queries.selectDestinationConversations().executeAsList().map { row ->
            DestinationConversation(
                id = row.id,
                label = protector.reveal(row.destination_label),
                displayName = protector.reveal(row.display_name),
                type = row.conversation_type.toConversationType(),
                isActive = row.is_active == 1L,
                lastSelectedAtEpochMillis = row.last_selected_at,
            )
        }
    }

    override suspend fun setDestinationConversationEnabled(id: String, enabled: Boolean) {
        withContext(Dispatchers.Default) {
            queries.setDestinationConversationActive(enabled.asLong(), id)
        }
    }

    override suspend fun saveTemplate(template: MessageTemplate) = withContext(Dispatchers.Default) {
        queries.transaction {
            queries.insertTemplate(
                id = template.id,
                template_name = protector.protect(template.name),
                transaction_type = template.transactionType.name,
                template_content = protector.protect(template.content),
                is_active = template.isActive.asLong(),
                template_version = template.version.toLong(),
                is_demonstration = template.isDemonstration.asLong(),
                updated_at = 0L,
            )
            queries.updateTemplate(
                template_name = protector.protect(template.name),
                transaction_type = template.transactionType.name,
                template_content = protector.protect(template.content),
                is_active = template.isActive.asLong(),
                template_version = template.version.toLong(),
                is_demonstration = template.isDemonstration.asLong(),
                updated_at = 0L,
                id = template.id,
            )
        }
    }

    override suspend fun getTemplates(): List<MessageTemplate> = withContext(Dispatchers.Default) {
        queries.selectTemplates().executeAsList().map { row ->
            MessageTemplate(
                id = row.id,
                name = protector.reveal(row.template_name),
                transactionType = row.transaction_type.toTransactionType(),
                content = protector.reveal(row.template_content),
                isActive = row.is_active == 1L,
                version = row.template_version.toInt(),
                isDemonstration = row.is_demonstration == 1L,
            )
        }
    }

    override suspend fun insertIncomingNotification(record: IncomingNotificationRecord): Boolean =
        withContext(Dispatchers.Default) {
            var inserted = false
            queries.transaction {
                queries.insertIncomingNotification(
                    id = record.id,
                    fingerprint = record.fingerprint,
                    conversation_id = record.conversationId,
                    package_name = record.packageName,
                    received_at = record.receivedAtEpochMillis,
                    content_retained = record.contentRetained?.let(protector::protect),
                    is_demonstration = record.isDemonstration.asLong(),
                )
                inserted = queries.lastChangeCount().executeAsOne() == 1L
            }
            inserted
        }

    override suspend fun isDuplicate(fingerprint: String): Boolean = withContext(Dispatchers.Default) {
        queries.notificationCountByFingerprint(fingerprint).executeAsOne() > 0L
    }

    override suspend fun seedDefaultConfiguration(updatedAtEpochMillis: Long) =
        withContext(Dispatchers.Default) {
            val rules = listOf(
                CalculationRuleDefinition(
                    id = "default-buy-rule-v1",
                    name = "BUY × 0.99",
                    transactionType = TransactionType.BUY,
                    adjustment = com.rateflow.domain.model.FixedDecimal.parse("0.99"),
                    decimalPrecision = 2,
                    roundingMode = "HALF_UP",
                    version = 2,
                    isActive = true,
                    isDemonstration = false,
                ),
                CalculationRuleDefinition(
                    id = "default-sell-rule-v1",
                    name = "SELL × 1.01",
                    transactionType = TransactionType.SELL,
                    adjustment = com.rateflow.domain.model.FixedDecimal.parse("1.01"),
                    decimalPrecision = 2,
                    roundingMode = "HALF_UP",
                    version = 2,
                    isActive = true,
                    isDemonstration = false,
                ),
            )
            val templates = listOf(TransactionType.BUY, TransactionType.SELL).map { type ->
                MessageTemplate(
                    id = "default-${type.name.lowercase()}-template-v1",
                    name = "${type.name} rate update",
                    transactionType = type,
                    content = "Today's updated {{transaction_type}} rate is {{adjusted_rate}}.\n\nThank you.",
                    isActive = true,
                    version = 1,
                    isDemonstration = false,
                )
            }
            queries.transaction {
                rules.forEach { rule ->
                    queries.insertCalculationRule(
                        id = rule.id,
                        rule_name = protector.protect(rule.name),
                        transaction_type = rule.transactionType.name,
                        adjustment_value = protector.protect(rule.adjustment.toPlainString()),
                        decimal_precision = rule.decimalPrecision.toLong(),
                        rounding_mode = rule.roundingMode,
                        rule_version = rule.version.toLong(),
                        is_active = rule.isActive.asLong(),
                        is_demonstration = rule.isDemonstration.asLong(),
                        updated_at = updatedAtEpochMillis,
                    )
                }
                templates.forEach { template ->
                    queries.insertTemplate(
                        id = template.id,
                        template_name = protector.protect(template.name),
                        transaction_type = template.transactionType.name,
                        template_content = protector.protect(template.content),
                        is_active = template.isActive.asLong(),
                        template_version = template.version.toLong(),
                        is_demonstration = template.isDemonstration.asLong(),
                        updated_at = updatedAtEpochMillis,
                    )
                }
            }
        }

    override suspend fun getActiveCalculationRule(
        transactionType: TransactionType,
    ): CalculationRuleDefinition? = withContext(Dispatchers.Default) {
        queries.selectActiveCalculationRuleByType(transactionType.name).executeAsOneOrNull()?.let { row ->
            CalculationRuleDefinition(
                id = row.id,
                name = protector.reveal(row.rule_name),
                transactionType = row.transaction_type.toTransactionType(),
                adjustment = com.rateflow.domain.model.FixedDecimal.parse(protector.reveal(row.adjustment_value)),
                decimalPrecision = row.decimal_precision.toInt(),
                roundingMode = row.rounding_mode,
                version = row.rule_version.toInt(),
                isActive = row.is_active == 1L,
                isDemonstration = row.is_demonstration == 1L,
            )
        }
    }

    override suspend fun getActiveTemplate(transactionType: TransactionType): MessageTemplate? =
        withContext(Dispatchers.Default) {
            queries.selectActiveTemplateByType(transactionType.name).executeAsOneOrNull()?.let { row ->
                MessageTemplate(
                    id = row.id,
                    name = protector.reveal(row.template_name),
                    transactionType = row.transaction_type.toTransactionType(),
                    content = protector.reveal(row.template_content),
                    isActive = row.is_active == 1L,
                    version = row.template_version.toInt(),
                    isDemonstration = row.is_demonstration == 1L,
                )
            }
        }

    override suspend fun getCalculationRule(id: String): CalculationRuleDefinition? =
        withContext(Dispatchers.Default) {
            queries.selectCalculationRuleById(id).executeAsOneOrNull()?.let { row ->
                CalculationRuleDefinition(
                    id = row.id,
                    name = protector.reveal(row.rule_name),
                    transactionType = row.transaction_type.toTransactionType(),
                    adjustment = com.rateflow.domain.model.FixedDecimal.parse(protector.reveal(row.adjustment_value)),
                    decimalPrecision = row.decimal_precision.toInt(),
                    roundingMode = row.rounding_mode,
                    version = row.rule_version.toInt(),
                    isActive = row.is_active == 1L,
                    isDemonstration = row.is_demonstration == 1L,
                )
            }
        }

    override suspend fun getTemplate(id: String): MessageTemplate? = withContext(Dispatchers.Default) {
        queries.selectTemplateById(id).executeAsOneOrNull()?.let { row ->
            MessageTemplate(
                id = row.id,
                name = protector.reveal(row.template_name),
                transactionType = row.transaction_type.toTransactionType(),
                content = protector.reveal(row.template_content),
                isActive = row.is_active == 1L,
                version = row.template_version.toInt(),
                isDemonstration = row.is_demonstration == 1L,
            )
        }
    }

    override suspend fun getDestinationConversation(id: String): DestinationConversation? =
        withContext(Dispatchers.Default) {
            queries.selectDestinationConversationById(id).executeAsOneOrNull()?.let { row ->
                DestinationConversation(
                    id = row.id,
                    label = protector.reveal(row.destination_label),
                    displayName = protector.reveal(row.display_name),
                    type = row.conversation_type.toConversationType(),
                    isActive = row.is_active == 1L,
                    lastSelectedAtEpochMillis = row.last_selected_at,
                )
            }
        }

    override suspend fun saveAutomationRule(rule: AutomationRuleDefinition, updatedAtEpochMillis: Long) {
        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.insertAutomationRule(
                    id = rule.id,
                    rule_name = protector.protect(rule.name),
                    is_active = rule.isActive.asLong(),
                    source_conversation_id = rule.sourceConversationId,
                    include_keywords = protector.protect(rule.includeKeywords.toStorageList()),
                    exclude_keywords = protector.protect(rule.excludeKeywords.toStorageList()),
                    keyword_match_mode = rule.keywordMatchMode.name,
                    content_regex = rule.contentRegex?.let(protector::protect),
                    fts_labels = protector.protect(rule.ftsLabels.toStorageList()),
                    gs_rate_labels = protector.protect(rule.gsRateLabels.toStorageList()),
                    calculation_input_field = rule.calculationInputField.name,
                    transaction_identification_method = rule.transactionIdentificationMethod.name,
                    calculation_rule_id = rule.calculationRuleId,
                    template_id = rule.templateId,
                    destination_conversation_id = rule.destinationConversationId,
                    priority = rule.priority.toLong(),
                    rule_version = rule.version.toLong(),
                    strip_tokens = protector.protect(rule.stripTokens.toStorageList()),
                    minimum_input_value = rule.minimumInputValue?.toPlainString()?.let(protector::protect),
                    maximum_input_value = rule.maximumInputValue?.toPlainString()?.let(protector::protect),
                    updated_at = updatedAtEpochMillis,
                )
                queries.updateAutomationRule(
                    rule_name = protector.protect(rule.name),
                    is_active = rule.isActive.asLong(),
                    source_conversation_id = rule.sourceConversationId,
                    include_keywords = protector.protect(rule.includeKeywords.toStorageList()),
                    exclude_keywords = protector.protect(rule.excludeKeywords.toStorageList()),
                    keyword_match_mode = rule.keywordMatchMode.name,
                    content_regex = rule.contentRegex?.let(protector::protect),
                    fts_labels = protector.protect(rule.ftsLabels.toStorageList()),
                    gs_rate_labels = protector.protect(rule.gsRateLabels.toStorageList()),
                    calculation_input_field = rule.calculationInputField.name,
                    transaction_identification_method = rule.transactionIdentificationMethod.name,
                    calculation_rule_id = rule.calculationRuleId,
                    template_id = rule.templateId,
                    destination_conversation_id = rule.destinationConversationId,
                    priority = rule.priority.toLong(),
                    rule_version = rule.version.toLong(),
                    strip_tokens = protector.protect(rule.stripTokens.toStorageList()),
                    minimum_input_value = rule.minimumInputValue?.toPlainString()?.let(protector::protect),
                    maximum_input_value = rule.maximumInputValue?.toPlainString()?.let(protector::protect),
                    updated_at = updatedAtEpochMillis,
                    id = rule.id,
                )
            }
        }
    }

    override suspend fun getAutomationRules(): List<AutomationRuleDefinition> = withContext(Dispatchers.Default) {
        queries.selectAutomationRules().executeAsList().map { row ->
            AutomationRuleDefinition(
                id = row.id,
                name = protector.reveal(row.rule_name),
                isActive = row.is_active == 1L,
                sourceConversationId = row.source_conversation_id,
                includeKeywords = protector.reveal(row.include_keywords).toStorageList(),
                excludeKeywords = protector.reveal(row.exclude_keywords).toStorageList(),
                keywordMatchMode = row.keyword_match_mode.toKeywordMatchMode(),
                contentRegex = row.content_regex?.let(protector::reveal),
                ftsLabels = protector.reveal(row.fts_labels).toStorageList(),
                gsRateLabels = protector.reveal(row.gs_rate_labels).toStorageList(),
                calculationInputField = row.calculation_input_field.toCalculationInputField(),
                transactionIdentificationMethod = row.transaction_identification_method.toTransactionIdentificationMethod(),
                calculationRuleId = row.calculation_rule_id,
                templateId = row.template_id,
                destinationConversationId = row.destination_conversation_id,
                priority = row.priority.toInt(),
                version = row.rule_version.toInt(),
                stripTokens = protector.reveal(row.strip_tokens).toStorageList(),
                minimumInputValue = row.minimum_input_value?.let(protector::reveal)?.let(com.rateflow.domain.model.FixedDecimal::parse),
                maximumInputValue = row.maximum_input_value?.let(protector::reveal)?.let(com.rateflow.domain.model.FixedDecimal::parse),
            )
        }
    }

    override suspend fun deleteAutomationRule(id: String) {
        withContext(Dispatchers.Default) {
            queries.deleteAutomationRule(id)
        }
    }

    override suspend fun saveProcessingDetails(record: ProcessingDetailsRecord) =
        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.insertParsedRate(
                    id = record.parsedRateId,
                    notification_id = record.notificationId,
                    fts_value = record.parseResult.fts?.toPlainString()?.let(protector::protect),
                    gs_rate_value = record.parseResult.gsRate?.toPlainString()?.let(protector::protect),
                    transaction_type = record.parseResult.transactionType.name,
                    parser_rule_version = record.parseResult.parserRuleVersion,
                    parsed_at = record.processedAtEpochMillis,
                )
                queries.insertValidationResult(
                    id = record.validationId,
                    parsed_rate_id = record.parsedRateId,
                    is_valid = record.validationResult.isValid.asLong(),
                    issue_codes = record.validationResult.issues.joinToString("|") { it.code },
                    issue_messages = protector.protect(record.validationResult.issues.joinToString("\n") { it.message }),
                    validated_at = record.processedAtEpochMillis,
                )

                val rule = record.calculationRule
                val calculation = record.calculationResult
                val calculationId = record.calculationResultId
                if (rule != null && calculation != null && calculationId != null) {
                    upsertCalculationRule(rule, record.processedAtEpochMillis)
                    queries.insertCalculationResult(
                        id = calculationId,
                        parsed_rate_id = record.parsedRateId,
                        calculation_rule_id = rule.id,
                        original_value = protector.protect(calculation.originalValue.toPlainString()),
                        adjustment_value = protector.protect(calculation.factor.toPlainString()),
                        calculated_value = protector.protect(calculation.value.toPlainString()),
                        rule_version = calculation.ruleVersion.toLong(),
                        calculated_at = record.processedAtEpochMillis,
                    )
                }

                record.template?.let { upsertTemplate(it, record.processedAtEpochMillis) }

                if (
                    calculationId != null && record.template != null &&
                    record.generatedMessageId != null && record.generatedMessage != null
                ) {
                    queries.insertGeneratedMessage(
                        id = record.generatedMessageId,
                        notification_id = record.notificationId,
                        parsed_rate_id = record.parsedRateId,
                        calculation_result_id = calculationId,
                        message_template_id = record.template.id,
                        destination_conversation_id = record.destinationConversationId,
                        generated_content = protector.protect(record.generatedMessage),
                        template_version = record.template.version.toLong(),
                        is_demonstration = record.isDemonstration.asLong(),
                        created_at = record.processedAtEpochMillis,
                    )
                }

                if (
                    record.approvalId != null && record.generatedMessageId != null &&
                    record.approvalStatus != null
                ) {
                    queries.insertApprovalRecord(
                        id = record.approvalId,
                        generated_message_id = record.generatedMessageId,
                        approval_status = record.approvalStatus.name,
                        rejection_reason = null,
                        content_version = 1L,
                        updated_at = record.processedAtEpochMillis,
                    )
                }

                record.events.forEach { event ->
                    queries.insertProcessingEvent(
                        id = event.id,
                        notification_id = record.notificationId,
                        stage = event.stage,
                        event_status = event.status,
                        detail = event.detail?.let(protector::protect),
                        occurred_at = event.occurredAtEpochMillis,
                    )
                }
                record.errors.forEachIndexed { index, issue ->
                    queries.insertErrorRecord(
                        id = "${record.validationId}-error-$index",
                        notification_id = record.notificationId,
                        error_code = issue.code,
                        error_message = protector.protect(issue.message),
                        stage = "VALIDATION",
                        occurred_at = record.processedAtEpochMillis,
                    )
                }
            }
        }

    override suspend fun getApprovalQueue(): List<ApprovalQueueItem> = withContext(Dispatchers.Default) {
        queries.selectApprovalQueue().executeAsList().map { row ->
            ApprovalQueueItem(
                approvalId = row.approval_id,
                generatedMessageId = row.generated_message_id,
                status = row.approval_status.toApprovalStatus(),
                sourceConversation = row.source_conversation?.let(protector::reveal) ?: "Unknown conversation",
                destinationConversationId = row.destination_conversation_id,
                destinationLabel = row.destination_label?.let(protector::reveal),
                destinationDisplayName = row.destination_display_name?.let(protector::reveal),
                sourceContent = row.content_retained?.let(protector::reveal),
                transactionType = row.transaction_type.toTransactionType(),
                ftsValue = row.fts_value?.let(protector::reveal),
                gsRateValue = row.gs_rate_value?.let(protector::reveal),
                calculationInputValue = protector.reveal(row.original_value),
                calculationFactor = protector.reveal(row.adjustment_value),
                calculatedValue = protector.reveal(row.calculated_value),
                decimalPrecision = row.decimal_precision.toInt(),
                roundingMode = row.rounding_mode,
                generatedMessage = protector.reveal(row.generated_content),
                ruleName = protector.reveal(row.rule_name),
                templateName = protector.reveal(row.template_name),
                templateVersion = row.template_version.toInt(),
                isValidationValid = row.is_valid == 1L,
                validationMessages = protector.reveal(row.issue_messages),
                isDemonstration = row.is_demonstration == 1L,
                createdAtEpochMillis = row.created_at,
                updatedAtEpochMillis = row.updated_at,
            )
        }
    }

    override suspend fun updateApprovalStatus(
        generatedMessageId: String,
        status: ApprovalStatus,
        rejectionReason: String?,
        updatedAtEpochMillis: Long,
    ) {
        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.updateApprovalStatus(
                    status.name,
                    rejectionReason?.let(protector::protect),
                    updatedAtEpochMillis,
                    generatedMessageId,
                )
                val notificationId = queries.selectNotificationIdByGeneratedMessage(generatedMessageId).executeAsOneOrNull()
                if (notificationId != null) {
                    val stage = when (status) {
                        ApprovalStatus.APPROVED -> "APPROVAL_APPROVED"
                        ApprovalStatus.REJECTED -> "APPROVAL_REJECTED"
                        ApprovalStatus.OPENED_IN_WHATSAPP -> "OPENED_IN_WHATSAPP"
                        ApprovalStatus.USER_CONFIRMED_SENT -> "SUBMITTED_BY_USER"
                        else -> "APPROVAL_STATUS_UPDATED"
                    }
                    val detail = rejectionReason?.takeIf { it.isNotBlank() }
                        ?: "Approval status updated to ${status.name}."
                    queries.insertProcessingEvent(
                        id = "approval-event-$generatedMessageId-$updatedAtEpochMillis",
                        notification_id = notificationId,
                        stage = stage,
                        event_status = "SUCCEEDED",
                        detail = protector.protect(detail),
                        occurred_at = updatedAtEpochMillis,
                    )
                }
            }
        }
    }

    override suspend fun updateGeneratedMessageContent(
        generatedMessageId: String,
        generatedContent: String,
        auditEventId: String,
        updatedAtEpochMillis: Long,
    ) {
        require(generatedContent.isNotBlank()) { "Generated message cannot be empty." }
        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.updateGeneratedMessageContent(protector.protect(generatedContent), generatedMessageId)
                queries.invalidateApprovalForGeneratedMessage(updatedAtEpochMillis, generatedMessageId)
                queries.insertGeneratedMessageAuditEvent(
                    auditEventId,
                    protector.protect("Generated message content edited; approval invalidated."),
                    updatedAtEpochMillis,
                    generatedMessageId,
                )
            }
        }
    }

    override suspend fun updateGeneratedMessageDestination(
        generatedMessageId: String,
        destinationConversationId: String?,
        auditEventId: String,
        updatedAtEpochMillis: Long,
    ) {
        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.updateGeneratedMessageDestination(destinationConversationId, generatedMessageId)
                queries.invalidateApprovalForGeneratedMessage(updatedAtEpochMillis, generatedMessageId)
                queries.insertGeneratedMessageAuditEvent(
                    auditEventId,
                    protector.protect("Destination selection changed; approval invalidated."),
                    updatedAtEpochMillis,
                    generatedMessageId,
                )
            }
        }
    }

    override suspend fun getCalculationRules(): List<CalculationRuleDefinition> = withContext(Dispatchers.Default) {
        queries.selectCalculationRules().executeAsList().map { row ->
            CalculationRuleDefinition(
                id = row.id,
                name = protector.reveal(row.rule_name),
                transactionType = row.transaction_type.toTransactionType(),
                adjustment = com.rateflow.domain.model.FixedDecimal.parse(protector.reveal(row.adjustment_value)),
                decimalPrecision = row.decimal_precision.toInt(),
                roundingMode = row.rounding_mode,
                version = row.rule_version.toInt(),
                isActive = row.is_active == 1L,
                isDemonstration = row.is_demonstration == 1L,
            )
        }
    }

    override suspend fun saveCalculationRule(
        rule: CalculationRuleDefinition,
        updatedAtEpochMillis: Long,
    ) = withContext(Dispatchers.Default) {
        queries.transaction { upsertCalculationRule(rule, updatedAtEpochMillis) }
    }

    override suspend fun getDashboardSummary(): DashboardSummary = withContext(Dispatchers.Default) {
        DashboardSummary(
            totalProcessed = queries.countIncomingNotifications().executeAsOne(),
            pendingApprovals = queries.countApprovalsByStatus(ApprovalStatus.PENDING_APPROVAL.name).executeAsOne(),
            approved = queries.countApprovalsByStatus(ApprovalStatus.APPROVED.name).executeAsOne(),
            rejected = queries.countApprovalsByStatus(ApprovalStatus.REJECTED.name).executeAsOne(),
            incomplete = queries.countInvalidValidations().executeAsOne(),
        )
    }

    override suspend fun getRecentActivity(limit: Long): List<ProcessingActivityItem> =
        withContext(Dispatchers.Default) {
            queries.selectRecentProcessingEvents(limit).executeAsList().map { row ->
                ProcessingActivityItem(
                    id = row.id,
                    stage = row.stage,
                    status = row.event_status,
                    detail = row.detail?.let(protector::reveal),
                    occurredAtEpochMillis = row.occurred_at,
                )
            }
        }

    override suspend fun getHistory(): List<HistoryItem> = withContext(Dispatchers.Default) {
        queries.selectHistory().executeAsList().map { row ->
            HistoryItem(
                notificationId = row.notification_id,
                conversationId = row.conversation_id,
                packageName = row.package_name,
                contentRetained = row.content_retained?.let(protector::reveal),
                isDemonstration = row.is_demonstration == 1L,
                sourceDefaultTransactionType = row.default_transaction_type.toDefaultTransactionType(),
                receivedAtEpochMillis = row.received_at,
                sourceConversation = row.source_conversation?.let(protector::reveal) ?: "Unknown conversation",
                transactionType = row.transaction_type?.toTransactionType() ?: TransactionType.UNKNOWN,
                ftsValue = row.fts_value?.let(protector::reveal),
                gsRateValue = row.gs_rate_value?.let(protector::reveal),
                originalRate = row.original_value?.let(protector::reveal),
                calculatedRate = row.calculated_value?.let(protector::reveal),
                status = inferHistoryStatus(row.approval_status, row.issue_codes, row.issue_messages),
                issueMessages = row.issue_messages?.let(protector::reveal).orEmpty(),
            )
        }
    }

    override suspend fun getNotificationReprocessContext(notificationId: String): NotificationReprocessContext? =
        withContext(Dispatchers.Default) {
            queries.selectNotificationReprocessContext(notificationId).executeAsOneOrNull()?.let { row ->
                NotificationReprocessContext(
                    notificationId = row.notification_id,
                    conversationId = row.conversation_id,
                    packageName = row.package_name,
                    contentRetained = row.content_retained?.let(protector::reveal),
                    isDemonstration = row.is_demonstration == 1L,
                    receivedAtEpochMillis = row.received_at,
                    sourceConversation = row.source_conversation?.let(protector::reveal),
                    sourceDefaultTransactionType = row.default_transaction_type.toDefaultTransactionType(),
                )
            }
        }

    override suspend fun getSetting(key: String): String? = withContext(Dispatchers.Default) {
        queries.selectSetting(key).executeAsOneOrNull()?.let(protector::reveal)
    }

    override suspend fun getSettings(): Map<String, String> = withContext(Dispatchers.Default) {
        queries.selectSettingsForProtection().executeAsList().associate { row ->
            row.setting_key to protector.reveal(row.setting_value)
        }
    }

    override suspend fun putSetting(key: String, value: String, updatedAtEpochMillis: Long) {
        withContext(Dispatchers.Default) {
            queries.upsertSetting(key, protector.protect(value), updatedAtEpochMillis)
        }
    }

    override suspend fun protectExistingSensitiveData() {
        withContext(Dispatchers.Default) {
            queries.transaction {
                queries.selectSettingsForProtection().executeAsList().forEach { row ->
                    queries.upsertSetting(row.setting_key, protector.protect(row.setting_value), row.updated_at)
                }
                queries.selectConversations().executeAsList().forEach { row ->
                    queries.updateConversation(
                        display_name = protector.protect(row.display_name),
                        conversation_type = row.conversation_type,
                        is_enabled = row.is_enabled,
                        default_transaction_type = row.default_transaction_type,
                        last_observed_at = row.last_observed_at,
                        id = row.id,
                    )
                }
                queries.selectDestinationConversations().executeAsList().forEach { row ->
                    queries.updateDestinationConversation(
                        destination_label = protector.protect(row.destination_label),
                        display_name = protector.protect(row.display_name),
                        conversation_type = row.conversation_type,
                        is_active = row.is_active,
                        last_selected_at = row.last_selected_at,
                        id = row.id,
                    )
                }
                queries.selectCalculationRules().executeAsList().forEach { row ->
                    queries.updateCalculationRule(
                        rule_name = protector.protect(row.rule_name),
                        transaction_type = row.transaction_type,
                        adjustment_value = protector.protect(row.adjustment_value),
                        decimal_precision = row.decimal_precision,
                        rounding_mode = row.rounding_mode,
                        rule_version = row.rule_version,
                        is_active = row.is_active,
                        is_demonstration = row.is_demonstration,
                        updated_at = row.updated_at,
                        id = row.id,
                    )
                }
                queries.selectTemplates().executeAsList().forEach { row ->
                    queries.updateTemplate(
                        template_name = protector.protect(row.template_name),
                        transaction_type = row.transaction_type,
                        template_content = protector.protect(row.template_content),
                        is_active = row.is_active,
                        template_version = row.template_version,
                        is_demonstration = row.is_demonstration,
                        updated_at = row.updated_at,
                        id = row.id,
                    )
                }
                queries.selectAutomationRules().executeAsList().forEach { row ->
                    queries.updateAutomationRule(
                        rule_name = protector.protect(row.rule_name),
                        is_active = row.is_active,
                        source_conversation_id = row.source_conversation_id,
                        include_keywords = protector.protect(row.include_keywords),
                        exclude_keywords = protector.protect(row.exclude_keywords),
                        keyword_match_mode = row.keyword_match_mode,
                        content_regex = row.content_regex?.let(protector::protect),
                        fts_labels = protector.protect(row.fts_labels),
                        gs_rate_labels = protector.protect(row.gs_rate_labels),
                        calculation_input_field = row.calculation_input_field,
                        transaction_identification_method = row.transaction_identification_method,
                        calculation_rule_id = row.calculation_rule_id,
                        template_id = row.template_id,
                        destination_conversation_id = row.destination_conversation_id,
                        priority = row.priority,
                        rule_version = row.rule_version,
                        strip_tokens = protector.protect(row.strip_tokens),
                        minimum_input_value = row.minimum_input_value?.let(protector::protect),
                        maximum_input_value = row.maximum_input_value?.let(protector::protect),
                        updated_at = row.updated_at,
                        id = row.id,
                    )
                }
                queries.selectNotificationsForProtection().executeAsList().forEach { row ->
                    queries.updateNotificationContentProtected(row.content_retained?.let(protector::protect), row.id)
                }
                queries.selectParsedRatesForProtection().executeAsList().forEach { row ->
                    queries.updateParsedRateProtected(
                        row.fts_value?.let(protector::protect),
                        row.gs_rate_value?.let(protector::protect),
                        row.id,
                    )
                }
                queries.selectValidationResultsForProtection().executeAsList().forEach { row ->
                    queries.updateValidationMessagesProtected(protector.protect(row.issue_messages), row.id)
                }
                queries.selectCalculationResultsForProtection().executeAsList().forEach { row ->
                    queries.updateCalculationResultProtected(
                        protector.protect(row.original_value),
                        protector.protect(row.adjustment_value),
                        protector.protect(row.calculated_value),
                        row.id,
                    )
                }
                queries.selectGeneratedMessagesForProtection().executeAsList().forEach { row ->
                    queries.updateGeneratedMessageContent(protector.protect(row.generated_content), row.id)
                }
                queries.selectApprovalReasonsForProtection().executeAsList().forEach { row ->
                    queries.updateApprovalReasonProtected(row.rejection_reason?.let(protector::protect), row.id)
                }
                queries.selectProcessingEventsForProtection().executeAsList().forEach { row ->
                    queries.updateProcessingEventDetailProtected(row.detail?.let(protector::protect), row.id)
                }
                queries.selectErrorsForProtection().executeAsList().forEach { row ->
                    queries.updateErrorMessageProtected(protector.protect(row.error_message), row.id)
                }
            }
        }
    }

    override suspend fun deleteNotificationsBefore(cutoffEpochMillis: Long) {
        withContext(Dispatchers.Default) {
            queries.deleteNotificationsBefore(cutoffEpochMillis)
        }
    }

    override suspend fun deleteConversationAndRecords(id: String) = withContext(Dispatchers.Default) {
        queries.transaction {
            queries.deleteNotificationsForConversation(id)
            queries.deleteMonitoredConversationById(id)
        }
    }

    override suspend fun deactivateLegacyConfiguration() = withContext(Dispatchers.Default) {
        queries.transaction {
            queries.deactivateLegacyCalculationRules()
            queries.deactivateLegacyTemplates()
        }
    }

    override suspend fun clearLocalData() = withContext(Dispatchers.Default) {
        queries.transaction {
            queries.deleteErrorRecords()
            queries.deleteProcessingEvents()
            queries.deleteApprovalRecords()
            queries.deleteGeneratedMessages()
            queries.deleteCalculationResults()
            queries.deleteValidationResults()
            queries.deleteParsedRates()
            queries.deleteIncomingNotifications()
            queries.deleteAutomationRules()
            queries.deleteMessageTemplates()
            queries.deleteCalculationRules()
            queries.deleteDestinationConversations()
            queries.deleteMonitoredConversations()
            queries.deleteApplicationSettings()
        }
    }

    private fun upsertCalculationRule(rule: CalculationRuleDefinition, updatedAtEpochMillis: Long) {
        queries.insertCalculationRule(
            id = rule.id,
            rule_name = protector.protect(rule.name),
            transaction_type = rule.transactionType.name,
            adjustment_value = protector.protect(rule.adjustment.toPlainString()),
            decimal_precision = rule.decimalPrecision.toLong(),
            rounding_mode = rule.roundingMode,
            rule_version = rule.version.toLong(),
            is_active = rule.isActive.asLong(),
            is_demonstration = rule.isDemonstration.asLong(),
            updated_at = updatedAtEpochMillis,
        )
        queries.updateCalculationRule(
            rule_name = protector.protect(rule.name),
            transaction_type = rule.transactionType.name,
            adjustment_value = protector.protect(rule.adjustment.toPlainString()),
            decimal_precision = rule.decimalPrecision.toLong(),
            rounding_mode = rule.roundingMode,
            rule_version = rule.version.toLong(),
            is_active = rule.isActive.asLong(),
            is_demonstration = rule.isDemonstration.asLong(),
            updated_at = updatedAtEpochMillis,
            id = rule.id,
        )
    }

    private fun upsertTemplate(template: MessageTemplate, updatedAtEpochMillis: Long) {
        queries.insertTemplate(
            id = template.id,
            template_name = protector.protect(template.name),
            transaction_type = template.transactionType.name,
            template_content = protector.protect(template.content),
            is_active = template.isActive.asLong(),
            template_version = template.version.toLong(),
            is_demonstration = template.isDemonstration.asLong(),
            updated_at = updatedAtEpochMillis,
        )
        queries.updateTemplate(
            template_name = protector.protect(template.name),
            transaction_type = template.transactionType.name,
            template_content = protector.protect(template.content),
            is_active = template.isActive.asLong(),
            template_version = template.version.toLong(),
            is_demonstration = template.isDemonstration.asLong(),
            updated_at = updatedAtEpochMillis,
            id = template.id,
        )
    }

    private fun Boolean.asLong(): Long = if (this) 1L else 0L

    private fun String.toConversationType(): ConversationType =
        ConversationType.entries.firstOrNull { it.name == this } ?: ConversationType.UNKNOWN

    private fun String.toTransactionType(): TransactionType =
        TransactionType.entries.firstOrNull { it.name == this } ?: TransactionType.UNKNOWN

    private fun String.toApprovalStatus(): ApprovalStatus =
        when (this) {
            "PREPARED_IN_WHATSAPP" -> ApprovalStatus.OPENED_IN_WHATSAPP
            else -> ApprovalStatus.entries.firstOrNull { it.name == this } ?: ApprovalStatus.PROCESSING_FAILED
        }

    private fun String.toKeywordMatchMode(): KeywordMatchMode =
        KeywordMatchMode.entries.firstOrNull { it.name == this } ?: KeywordMatchMode.ANY

    private fun String.toCalculationInputField(): CalculationInputField =
        CalculationInputField.entries.firstOrNull { it.name == this } ?: CalculationInputField.FTS

    private fun String.toTransactionIdentificationMethod(): TransactionIdentificationMethod =
        TransactionIdentificationMethod.entries.firstOrNull { it.name == this }
            ?: TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT

    private fun List<String>.toStorageList(): String =
        map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\u001F")

    private fun String.toStorageList(): List<String> =
        takeIf { it.isNotEmpty() }?.split("\u001F").orEmpty()

    private fun inferHistoryStatus(
        approvalStatus: String?,
        issueCodes: String?,
        issueMessages: String?,
    ): String {
        if (!approvalStatus.isNullOrBlank()) {
            return if (approvalStatus == "PREPARED_IN_WHATSAPP") "OPENED_IN_WHATSAPP" else approvalStatus
        }
        val codes = issueCodes.orEmpty().split('|').map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val manualReviewCodes = setOf(
            "UNKNOWN_TRANSACTION",
            "AMBIGUOUS_TRANSACTION",
            "INVALID_TRANSACTION",
            "TRANSACTION_SIDE_CONFLICT",
            "RULE_CONFLICT",
            "MISSING_CALCULATION_INPUT",
        )
        return when {
            codes.intersect(manualReviewCodes).isNotEmpty() -> "NEEDS_MANUAL_REVIEW"
            issueMessages.isNullOrBlank() -> "OBSERVED"
            else -> "INCOMPLETE"
        }
    }

    private fun String?.toDefaultTransactionType(): TransactionType? = when (this) {
        TransactionType.BUY.name -> TransactionType.BUY
        TransactionType.SELL.name -> TransactionType.SELL
        else -> null
    }
}