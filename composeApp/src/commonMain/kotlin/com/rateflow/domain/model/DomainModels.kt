package com.rateflow.domain.model

import kotlin.math.abs
import kotlin.math.max

enum class TransactionType {
    BUY,
    SELL,
    UNKNOWN,
    AMBIGUOUS,
}

enum class CalculationInputField {
    FTS,
    GS_RATE,
}

enum class KeywordMatchMode {
    ANY,
    ALL,
}

enum class TransactionIdentificationMethod {
    KEYWORD,
    SOURCE_DEFAULT,
    KEYWORD_THEN_SOURCE_DEFAULT,
    MANUAL_REQUIRED,
}

enum class ApprovalStatus {
    PENDING_APPROVAL,
    NEEDS_MANUAL_REVIEW,
    APPROVED,
    REJECTED,
    INCOMPLETE,
    PROCESSING_FAILED,
    OPENED_IN_WHATSAPP,
    PREPARED_IN_WHATSAPP,
    USER_CONFIRMED_SENT,
}

enum class ApprovalEvent {
    APPROVE,
    REJECT,
    CONTENT_CHANGED,
    PREPARE_IN_WHATSAPP,
    CONFIRM_SENT,
}

enum class ConversationType {
    GROUP,
    INDIVIDUAL,
    UNKNOWN,
}

@ConsistentCopyVisibility
data class FixedDecimal private constructor(
    val unscaledValue: Long,
    val scale: Int,
) : Comparable<FixedDecimal> {
    init {
        require(scale in 0..9) { "Decimal scale must be between 0 and 9." }
    }

    fun rounded(targetScale: Int): FixedDecimal {
        require(targetScale in 0..9) { "Target scale must be between 0 and 9." }
        if (targetScale == scale) return this
        if (targetScale > scale) {
            return FixedDecimal(unscaledValue * powerOfTen(targetScale - scale), targetScale)
        }

        val divisor = powerOfTen(scale - targetScale)
        val quotient = unscaledValue / divisor
        val remainder = unscaledValue % divisor
        val rounded = if (abs(remainder) * 2 >= divisor) {
            quotient + if (unscaledValue >= 0) 1 else -1
        } else {
            quotient
        }
        return FixedDecimal(rounded, targetScale)
    }

    operator fun plus(other: FixedDecimal): FixedDecimal {
        val commonScale = max(scale, other.scale)
        val left = unscaledValue * powerOfTen(commonScale - scale)
        val right = other.unscaledValue * powerOfTen(commonScale - other.scale)
        return FixedDecimal(left + right, commonScale)
    }

    operator fun minus(other: FixedDecimal): FixedDecimal {
        val commonScale = max(scale, other.scale)
        val left = unscaledValue * powerOfTen(commonScale - scale)
        val right = other.unscaledValue * powerOfTen(commonScale - other.scale)
        return FixedDecimal(left - right, commonScale)
    }

    override fun compareTo(other: FixedDecimal): Int {
        val difference = this - other
        return difference.unscaledValue.compareTo(0)
    }

    fun toPlainString(): String {
        val negative = unscaledValue < 0
        val digits = abs(unscaledValue).toString().padStart(scale + 1, '0')
        val unsigned = if (scale == 0) {
            digits
        } else {
            "${digits.dropLast(scale)}.${digits.takeLast(scale)}"
        }
        return if (negative) "-$unsigned" else unsigned
    }

    override fun toString(): String = toPlainString()

    companion object {
        private val decimalPattern = Regex("^[+-]?\\d+(?:\\.\\d+)?$")

        fun parse(value: String): FixedDecimal {
            val normalized = value.trim()
            require(decimalPattern.matches(normalized)) { "Invalid decimal value: $value" }

            val negative = normalized.startsWith('-')
            val unsigned = normalized.removePrefix("+").removePrefix("-")
            val parts = unsigned.split('.', limit = 2)
            val fraction = parts.getOrElse(1) { "" }
            require(fraction.length <= 9) { "Decimal precision exceeds 9 digits." }

            val digits = (parts[0] + fraction).trimStart('0').ifEmpty { "0" }
            require(digits.length <= 18) { "Decimal value is too large." }
            val unscaled = digits.toLong()
            return FixedDecimal(if (negative) -unscaled else unscaled, fraction.length)
        }

        private fun powerOfTen(exponent: Int): Long {
            var value = 1L
            repeat(exponent) { value *= 10L }
            return value
        }
    }
}

data class ProcessingIssue(
    val code: String,
    val message: String,
)

data class ParseResult(
    val fts: FixedDecimal?,
    val gsRate: FixedDecimal?,
    val transactionType: TransactionType,
    val fields: Map<String, String>,
    val issues: List<ProcessingIssue>,
    val parserRuleVersion: String,
)

data class ValidationResult(
    val issues: List<ProcessingIssue>,
) {
    val isValid: Boolean = issues.isEmpty()
}

data class CalculationResult(
    val inputField: CalculationInputField,
    val originalValue: FixedDecimal,
    val factor: FixedDecimal,
    val value: FixedDecimal,
    val formula: String,
    val transactionType: TransactionType,
    val ruleName: String,
    val ruleVersion: Int,
    val isDemonstration: Boolean,
)

data class CalculationRuleDefinition(
    val id: String,
    val name: String,
    val transactionType: TransactionType,
    val adjustment: FixedDecimal,
    val decimalPrecision: Int,
    val roundingMode: String,
    val version: Int,
    val isActive: Boolean,
    val isDemonstration: Boolean,
)

data class MessageTemplate(
    val id: String,
    val name: String,
    val transactionType: TransactionType,
    val content: String,
    val isActive: Boolean,
    val version: Int,
    val isDemonstration: Boolean,
)

data class TemplateResult(
    val content: String?,
    val issues: List<ProcessingIssue>,
) {
    val isValid: Boolean = content != null && issues.isEmpty()
}

data class MonitoredConversation(
    val id: String,
    val displayName: String,
    val type: ConversationType,
    val isEnabled: Boolean,
    val defaultTransactionType: TransactionType?,
    val lastObservedAtEpochMillis: Long?,
)

data class DestinationConversation(
    val id: String,
    val label: String,
    val displayName: String,
    val type: ConversationType,
    val isActive: Boolean,
    val lastSelectedAtEpochMillis: Long?,
)

data class AutomationRuleDefinition(
    val id: String,
    val name: String,
    val isActive: Boolean,
    val sourceConversationId: String?,
    val includeKeywords: List<String>,
    val excludeKeywords: List<String>,
    val keywordMatchMode: KeywordMatchMode,
    val contentRegex: String?,
    val ftsLabels: List<String>,
    val gsRateLabels: List<String>,
    val calculationInputField: CalculationInputField,
    val transactionIdentificationMethod: TransactionIdentificationMethod,
    val calculationRuleId: String,
    val templateId: String,
    val destinationConversationId: String?,
    val priority: Int,
    val version: Int,
    val stripTokens: List<String> = emptyList(),
    val minimumInputValue: FixedDecimal? = null,
    val maximumInputValue: FixedDecimal? = null,
)

data class RawNotification(
    val packageName: String,
    val notificationKey: String,
    val title: String?,
    val text: String?,
    val conversationTitle: String?,
    val timestampEpochMillis: Long,
)

data class NormalizedNotification(
    val packageName: String,
    val notificationKey: String,
    val conversationKey: String?,
    val conversationDisplayName: String?,
    val content: String,
    val timestampEpochMillis: Long,
    val isSupportedSource: Boolean,
    val isIdentityReliable: Boolean,
    val issues: List<ProcessingIssue>,
)