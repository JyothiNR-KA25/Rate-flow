package com.rateflow.domain.validator

import com.rateflow.domain.model.ParseResult
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.model.ValidationResult

interface RateValidator {
    fun validate(
        parseResult: ParseResult,
        hasCalculationRule: Boolean,
        hasTemplate: Boolean,
    ): ValidationResult
}

class DemonstrationValidator(
    private val decimalPrecision: Int,
) : RateValidator {
    override fun validate(
        parseResult: ParseResult,
        hasCalculationRule: Boolean,
        hasTemplate: Boolean,
    ): ValidationResult {
        val issues = parseResult.issues.toMutableList()
        if (parseResult.fts == null && issues.none { it.code.contains("FTS") }) {
            issues += ProcessingIssue("MISSING_FTS", "FTS is required.")
        }
        if (parseResult.gsRate == null && issues.none { it.code.contains("GS_RATE") }) {
            issues += ProcessingIssue("MISSING_GS_RATE", "G/S Rate is required.")
        }
        if (parseResult.gsRate != null && parseResult.gsRate.scale > decimalPrecision) {
            issues += ProcessingIssue(
                "INVALID_PRECISION",
                "G/S Rate must use no more than $decimalPrecision decimal places.",
            )
        }
        if (parseResult.transactionType !in setOf(TransactionType.BUY, TransactionType.SELL)) {
            issues += ProcessingIssue("INVALID_TRANSACTION", "A single BUY or SELL type is required.")
        }
        if (!hasCalculationRule) {
            issues += ProcessingIssue("CALCULATION_RULE_UNAVAILABLE", "No calculation rule is configured.")
        }
        if (!hasTemplate) {
            issues += ProcessingIssue("TEMPLATE_UNAVAILABLE", "No active message template is configured.")
        }
        return ValidationResult(issues.distinctBy { it.code })
    }
}