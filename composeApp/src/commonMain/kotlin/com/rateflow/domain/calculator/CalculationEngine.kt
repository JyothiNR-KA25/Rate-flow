package com.rateflow.domain.calculator

import com.rateflow.domain.model.CalculationResult
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode

interface CalculationEngine {
    fun calculate(
        inputField: CalculationInputField,
        transactionType: TransactionType,
        originalValue: FixedDecimal,
        factor: FixedDecimal,
        decimalPrecision: Int,
        roundingMode: String,
        ruleName: String,
        ruleVersion: Int,
        isDemonstrationRule: Boolean,
    ): CalculationResult
}

class DeterministicCalculationEngine : CalculationEngine {
    override fun calculate(
        inputField: CalculationInputField,
        transactionType: TransactionType,
        originalValue: FixedDecimal,
        factor: FixedDecimal,
        decimalPrecision: Int,
        roundingMode: String,
        ruleName: String,
        ruleVersion: Int,
        isDemonstrationRule: Boolean,
    ): CalculationResult {
        require(transactionType == TransactionType.BUY || transactionType == TransactionType.SELL) {
            "A known BUY or SELL transaction type is required."
        }

        val source = originalValue.toPlainString().toBigDecimal()
        val multiplier = factor.toPlainString().toBigDecimal()
        val parsedRoundingMode = runCatching { RoundingMode.valueOf(roundingMode) }
            .getOrElse { throw IllegalArgumentException("Unsupported rounding mode: $roundingMode") }
        val rounded = source.multiply(multiplier).setScale(decimalPrecision, parsedRoundingMode)
        val calculated = FixedDecimal.parse(rounded.toPlainString())

        return CalculationResult(
            inputField = inputField,
            originalValue = originalValue,
            factor = factor,
            value = calculated,
            formula = "${inputField.name} × ${factor.toPlainString()}",
            transactionType = transactionType,
            ruleName = ruleName,
            ruleVersion = ruleVersion,
            isDemonstration = isDemonstrationRule,
        )
    }
}