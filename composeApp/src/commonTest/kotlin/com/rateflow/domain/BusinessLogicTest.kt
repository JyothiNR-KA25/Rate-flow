package com.rateflow.domain

import com.rateflow.domain.calculator.DemonstrationCalculationEngine
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.parser.DemonstrationRateParser
import com.rateflow.domain.template.DeterministicTemplateEngine
import com.rateflow.domain.validator.DemonstrationValidator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BusinessLogicTest {
    private val parser = DemonstrationRateParser()

    @Test
    fun parsesSyntheticBuyMessage() {
        val result = parser.parse("FTS: 2650\nG/S Rate: 85.50\nBUY")

        assertEquals("2650", result.fts?.toPlainString())
        assertEquals("85.50", result.gsRate?.toPlainString())
        assertEquals(TransactionType.BUY, result.transactionType)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun parsesFlattenedWhatsAppNotificationContent() {
        val result = parser.parse("Rates Desk: FTS: 2650 G/S Rate: 86.50 BUY")

        assertEquals("2650", result.fts?.toPlainString())
        assertEquals("86.50", result.gsRate?.toPlainString())
        assertEquals(TransactionType.BUY, result.transactionType)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun parsesPunctuationSeparatedWhatsAppNotificationContent() {
        val result = parser.parse("Rates Desk: FTS: 2650, G/S Rate: 88.50, BUY")

        assertEquals("2650", result.fts?.toPlainString())
        assertEquals("88.50", result.gsRate?.toPlainString())
        assertEquals(TransactionType.BUY, result.transactionType)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun reportsMissingAndInvalidValues() {
        val missing = parser.parse("G/S Rate: 85.50\nBUY")
        val invalid = parser.parse("FTS: 2650\nG/S Rate: eighty-five\nBUY")

        assertTrue(missing.issues.any { it.code == "MISSING_FTS" })
        assertTrue(invalid.issues.any { it.code == "INVALID_GS_RATE" })
        assertNull(invalid.gsRate)
    }

    @Test
    fun reportsMissingGsRateAndTruncatedContent() {
        val missing = parser.parse("FTS: 2650\nSELL")
        val truncated = parser.parse("FTS: 2650\nG/S Rate: 85.50\nBUY...")

        assertTrue(missing.issues.any { it.code == "MISSING_GS_RATE" })
        assertTrue(truncated.issues.any { it.code == "INCOMPLETE_CONTENT" })
    }

    @Test
    fun reportsUnknownAmbiguousAndMultipleMatches() {
        val unknown = parser.parse("FTS: 2650\nG/S Rate: 85.50")
        val ambiguous = parser.parse("FTS: 2650\nG/S Rate: 85.50\nBUY SELL")
        val multiple = parser.parse("FTS: 2650\nG/S Rate: 85.50\nG/S Rate: 86.00\nBUY")

        assertEquals(TransactionType.UNKNOWN, unknown.transactionType)
        assertEquals(TransactionType.AMBIGUOUS, ambiguous.transactionType)
        assertTrue(multiple.issues.any { it.code == "MULTIPLE_GS_RATE" })
    }

    @Test
    fun appliesDemoCalculationWithExactDecimalPrecision() {
        val engine = DemonstrationCalculationEngine()
        val original = FixedDecimal.parse("85.50")
        val adjustment = FixedDecimal.parse("10")

        assertEquals("95.50", engine.calculate(TransactionType.BUY, original, adjustment, 2).value.toPlainString())
        assertEquals("75.50", engine.calculate(TransactionType.SELL, original, adjustment, 2).value.toPlainString())
        assertEquals("85.56", FixedDecimal.parse("85.555").rounded(2).toPlainString())
    }

    @Test
    fun validatesRequiredFieldsPrecisionRuleAndTemplate() {
        val validator = DemonstrationValidator(decimalPrecision = 2)
        val valid = parser.parse("FTS: 2650\nG/S Rate: 85.50\nSELL")
        val excessivePrecision = parser.parse("FTS: 2650\nG/S Rate: 85.555\nSELL")

        assertTrue(validator.validate(valid, hasCalculationRule = true, hasTemplate = true).isValid)
        assertFalse(validator.validate(excessivePrecision, true, true).isValid)
        assertFalse(validator.validate(valid, hasCalculationRule = false, hasTemplate = true).isValid)
        assertFalse(validator.validate(valid, hasCalculationRule = true, hasTemplate = false).isValid)
    }

    @Test
    fun rendersOnlyResolvedStructuredTemplateVariables() {
        val engine = DeterministicTemplateEngine()
        val template = MessageTemplate(
            id = "template-buy",
            name = "Demo BUY",
            transactionType = TransactionType.BUY,
            content = "Today's updated {{transaction_type}} rate is {{adjusted_rate}}.\n\nThank you.",
            isActive = true,
            version = 1,
            isDemonstration = true,
        )

        val rendered = engine.render(
            template,
            mapOf("transaction_type" to "BUY", "adjusted_rate" to "95.50"),
        )

        assertEquals("Today's updated BUY rate is 95.50.\n\nThank you.", rendered.content)
        assertTrue(rendered.issues.isEmpty())
    }

    @Test
    fun rejectsMissingVariablesAndOriginalMessageVariable() {
        val engine = DeterministicTemplateEngine()
        val unresolved = MessageTemplate("one", "Missing", TransactionType.BUY, "Rate: {{adjusted_rate}}", true, 1, true)
        val unsafe = MessageTemplate("two", "Unsafe", TransactionType.BUY, "{{original_message}}", true, 1, true)

        assertFalse(engine.render(unresolved, emptyMap()).isValid)
        assertTrue(engine.validate(unsafe).issues.any { it.code == "FORBIDDEN_VARIABLE" })
    }
}