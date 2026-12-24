package com.rateflow.domain

import com.rateflow.domain.calculator.DeterministicCalculationEngine
import com.rateflow.domain.format.formatDecimalForMessage
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.parser.DeterministicRateParser
import com.rateflow.domain.template.DeterministicTemplateEngine
import com.rateflow.domain.validator.DeterministicValidator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BusinessLogicTest {
    private val parser = DeterministicRateParser()

    @Test
    fun parsesSyntheticBuyMessage() {
        val result = parser.parse("FTS: 2650\nG/S Rate: 85.50\nBUY")

        assertEquals("2650", result.fts?.toPlainString())
        assertEquals("85.50", result.gsRate?.toPlainString())
        assertEquals(TransactionType.BUY, result.transactionType)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun parsesPhysicalPhoneFixtureWithTrailingPunctuation() {
        val result = parser.parse("FTS: 1000\nG/S Rate: 85.50\nBUY.")

        assertEquals("1000", result.fts?.toPlainString())
        assertEquals("85.50", result.gsRate?.toPlainString())
        assertEquals(TransactionType.BUY, result.transactionType)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun parsesFlexibleUserFormattingWithoutGuessing() {
        val messages = listOf(
            "FTS:1000 G/S Rate:85.50 BUY.",
            "FTS = 1,000; G/S Rate = 85.50; BUY!",
            "FTS - 1000 | G/S Rate - 85.50 | BUY",
            "FTS\n1000\nG/S    Rate\n85.50\nBUY",
            "Update 🔹 FTS👉1000. 🔸 G/S Rate👉85.50. BUY ✅",
            "#FTS#1000, @G/S Rate@85.50, BUY.",
        )

        messages.forEach { message ->
            val result = parser.parse(message)
            assertEquals("1000", result.fts?.toPlainString(), message)
            assertEquals("85.50", result.gsRate?.toPlainString(), message)
            assertEquals(TransactionType.BUY, result.transactionType, message)
            assertTrue(result.issues.isEmpty(), "$message: ${result.issues}")
        }
    }

    @Test
    fun rejectsUnlabeledAndMalformedNumbers() {
        val unrelated = parser.parse("FTS account reference 1000, G/S Rate: 85.50 BUY")
        val malformed = parser.parse("FTS: 1,,000, G/S Rate: 85.50 BUY")

        assertNull(unrelated.fts)
        assertTrue(unrelated.issues.any { it.code == "INVALID_FTS" })
        assertNull(malformed.fts)
        assertTrue(malformed.issues.any { it.code == "INVALID_FTS" })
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
        val engine = DeterministicCalculationEngine()
        val original = FixedDecimal.parse("10000")
        val buyFactor = FixedDecimal.parse("0.99")
        val sellFactor = FixedDecimal.parse("1.01")

        assertEquals(
            "9900.00",
            engine.calculate(
                CalculationInputField.FTS,
                TransactionType.BUY,
                original,
                buyFactor,
                2,
                "HALF_UP",
                "BUY × 0.99",
                1,
                false,
            ).value.toPlainString(),
        )
        assertEquals(
            "10100.00",
            engine.calculate(
                CalculationInputField.FTS,
                TransactionType.SELL,
                original,
                sellFactor,
                2,
                "HALF_UP",
                "SELL × 1.01",
                1,
                false,
            ).value.toPlainString(),
        )
        assertEquals("85.56", FixedDecimal.parse("85.555").rounded(2).toPlainString())
    }

    @Test
    fun supportsEveryConfiguredRoundingMode() {
        val engine = DeterministicCalculationEngine()
        val expected = mapOf(
            "HALF_UP" to "1.01",
            "HALF_EVEN" to "1.00",
            "DOWN" to "1.00",
            "UP" to "1.01",
            "FLOOR" to "1.00",
            "CEILING" to "1.01",
        )

        expected.forEach { (roundingMode, value) ->
            val result = engine.calculate(
                CalculationInputField.FTS,
                TransactionType.BUY,
                FixedDecimal.parse("1.005"),
                FixedDecimal.parse("1"),
                2,
                roundingMode,
                "Rounding test",
                1,
                false,
            )
            assertEquals(value, result.value.toPlainString(), roundingMode)
        }
        assertFailsWith<IllegalArgumentException> {
            engine.calculate(
                CalculationInputField.FTS,
                TransactionType.BUY,
                FixedDecimal.parse("1"),
                FixedDecimal.parse("1"),
                2,
                "UNSUPPORTED",
                "Invalid rounding",
                1,
                false,
            )
        }
    }

    @Test
    fun formatsTemplateNumbersWithConfigurableGrouping() {
        val value = FixedDecimal.parse("10100.00")

        assertEquals("10,100.00", formatDecimalForMessage(value, useGrouping = true))
        assertEquals("10100.00", formatDecimalForMessage(value, useGrouping = false))
    }

    @Test
    fun validatesRequiredFieldsPrecisionRuleAndTemplate() {
        val validator = DeterministicValidator(decimalPrecision = 2)
        val valid = parser.parse("FTS: 2650\nG/S Rate: 85.50\nSELL")
        val excessivePrecision = parser.parse("FTS: 2650\nG/S Rate: 85.555\nSELL")

        assertTrue(
            validator.validate(
                valid,
                hasCalculationRule = true,
                hasTemplate = true,
                calculationInputField = CalculationInputField.FTS,
            ).isValid,
        )
        assertFalse(validator.validate(excessivePrecision, true, true, CalculationInputField.GS_RATE).isValid)
        assertFalse(validator.validate(valid, hasCalculationRule = false, hasTemplate = true, calculationInputField = CalculationInputField.FTS).isValid)
        assertFalse(validator.validate(valid, hasCalculationRule = true, hasTemplate = false, calculationInputField = CalculationInputField.FTS).isValid)
    }

    @Test
    fun treatsGsRateAsOptionalOnlyWhenFtsIsCalculationInput() {
        val validator = DeterministicValidator(decimalPrecision = 2)
        val ftsOnly = parser.parse("FTS: 10000\nBUY")

        assertTrue(
            validator.validate(
                ftsOnly,
                hasCalculationRule = true,
                hasTemplate = true,
                calculationInputField = CalculationInputField.FTS,
            ).isValid,
        )
        assertFalse(
            validator.validate(
                ftsOnly,
                hasCalculationRule = true,
                hasTemplate = true,
                calculationInputField = CalculationInputField.GS_RATE,
            ).isValid,
        )
    }

    @Test
    fun rendersOnlyResolvedStructuredTemplateVariables() {
        val engine = DeterministicTemplateEngine()
        val template = MessageTemplate(
            id = "template-buy",
            name = "Demo BUY",
            transactionType = TransactionType.BUY,
            content = "Today's updated {TRANSACTION_TYPE} rate is {ADJUSTED_RATE}.\n\nThank you.",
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
    fun rendersEverySupportedTemplateVariableForBuyAndSell() {
        val engine = DeterministicTemplateEngine()
        val commonValues = mapOf(
            "fts" to "10,000",
            "gs_rate" to "85.50",
            "adjusted_rate" to "9,900.00",
            "source_name" to "Mounika Reddy",
            "date" to "2026-12-23",
            "time" to "10:30:00",
        )
        val buy = engine.render(
            MessageTemplate(
                "all-buy",
                "All BUY variables",
                TransactionType.BUY,
                "{SOURCE_NAME}|{DATE}|{TIME}|{FTS}|{GS_RATE}|{TRANSACTION_TYPE}|{ADJUSTED_RATE}|{BUY_RATE}",
                true,
                1,
                false,
            ),
            commonValues + mapOf("transaction_type" to "BUY", "buy_rate" to "9,900.00"),
        )
        val sell = engine.render(
            MessageTemplate("all-sell", "SELL variable", TransactionType.SELL, "{{SELL_RATE}}", true, 1, false),
            mapOf("sell_rate" to "10,100.00"),
        )

        assertEquals("Mounika Reddy|2026-12-23|10:30:00|10,000|85.50|BUY|9,900.00|9,900.00", buy.content)
        assertEquals("10,100.00", sell.content)
        assertTrue(buy.issues.isEmpty())
        assertTrue(sell.issues.isEmpty())
    }

    @Test
    fun rejectsEmptyInactiveAndUnknownTemplateContent() {
        val engine = DeterministicTemplateEngine()

        assertTrue(
            engine.validate(MessageTemplate("empty", "Empty", TransactionType.BUY, "", true, 1, false))
                .issues.any { it.code == "EMPTY_TEMPLATE" },
        )
        assertTrue(
            engine.validate(MessageTemplate("inactive", "Inactive", TransactionType.BUY, "Rate", false, 1, false))
                .issues.any { it.code == "INACTIVE_TEMPLATE" },
        )
        assertTrue(
            engine.validate(MessageTemplate("unknown", "Unknown", TransactionType.BUY, "{NOT_SUPPORTED}", true, 1, false))
                .issues.any { it.code == "UNKNOWN_VARIABLE" },
        )
    }

    @Test
    fun rejectsMissingVariablesAndOriginalMessageVariable() {
        val engine = DeterministicTemplateEngine()
        val unresolved = MessageTemplate("one", "Missing", TransactionType.BUY, "BUY: {BUY_RATE}", true, 1, true)
        val unsafe = MessageTemplate("two", "Unsafe", TransactionType.BUY, "{{original_message}}", true, 1, true)

        assertFalse(engine.render(unresolved, emptyMap()).isValid)
        assertTrue(engine.validate(unsafe).issues.any { it.code == "FORBIDDEN_VARIABLE" })
    }
}