package com.rateflow.domain.calculator

import com.rateflow.domain.model.CalculationResult
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.TransactionType

interface CalculationEngine {
    fun calculate(
        transactionType: TransactionType,
        originalValue: FixedDecimal,
        adjustment: FixedDecimal,
        decimalPrecision: Int,
    ): CalculationResult
}

class DemonstrationCalculationEngine : CalculationEngine {
    override fun calculate(
        transactionType: TransactionType,
        originalValue: FixedDecimal,
        adjustment: FixedDecimal,
        decimalPrecision: Int,
    ): CalculationResult {
        require(transactionType == TransactionType.BUY || transactionType == TransactionType.SELL) {
            "A known BUY or SELL transaction type is required."
        }

        val calculated = when (transactionType) {
            TransactionType.BUY -> originalValue + adjustment
            TransactionType.SELL -> originalValue - adjustment
            else -> error("Unsupported transaction type.")
        }.rounded(decimalPrecision)

        return CalculationResult(
            originalValue = originalValue,
            adjustment = adjustment,
            value = calculated,
            transactionType = transactionType,
            ruleName = "Demonstration ${transactionType.name} adjustment",
            ruleVersion = 1,
            isDemonstration = true,
        )
    }
}