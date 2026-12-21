package com.rateflow.domain

import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.workflow.AutomationRuleMatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutomationRuleMatcherTest {
    private val matcher = AutomationRuleMatcher()

    @Test
    fun matchesSourceKeywordsExclusionsAndSafeRegex() {
        val rule = rule(
            includeKeywords = listOf("FTS", "urgent"),
            excludeKeywords = listOf("ignore"),
            keywordMatchMode = KeywordMatchMode.ALL,
            contentRegex = "FTS\\s*:\\s*[0-9,]+",
        )

        val result = matcher.select(
            rules = listOf(rule),
            conversationId = "source-one",
            content = "URGENT update FTS: 10,000 BUY",
        )

        assertEquals(rule.id, result.selectedRule?.id)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun excludesContentAndSelectsHighestPriorityRule() {
        val low = rule(id = "low", priority = 1, includeKeywords = listOf("FTS"))
        val high = rule(id = "high", priority = 10, includeKeywords = listOf("FTS"))
        val excluded = rule(id = "excluded", priority = 20, excludeKeywords = listOf("cancel"))

        val result = matcher.select(
            rules = listOf(low, high, excluded),
            conversationId = "source-one",
            content = "cancel previous note; new FTS: 10000 BUY",
        )

        assertEquals("high", result.selectedRule?.id)
    }

    @Test
    fun flagsConflictingRulesAtSamePriority() {
        val buyTemplateRule = rule(id = "first", priority = 5, templateId = "buy-template")
        val alternateTemplateRule = rule(id = "second", priority = 5, templateId = "alternate-template")

        val result = matcher.select(
            rules = listOf(buyTemplateRule, alternateTemplateRule),
            conversationId = "source-one",
            content = "FTS: 10000 BUY",
        )

        assertNull(result.selectedRule)
        assertTrue(result.issues.any { it.code == "AUTOMATION_RULE_CONFLICT" })
    }

    @Test
    fun rejectsUnsafeOrInvalidRegularExpressions() {
        val unsafe = rule(contentRegex = "(a+)+$")

        val result = matcher.select(
            rules = listOf(unsafe),
            conversationId = "source-one",
            content = "FTS: 10000 BUY",
        )

        assertNull(result.selectedRule)
        assertTrue(result.issues.any { it.code == "AUTOMATION_RULE_REGEX_INVALID" })
    }

    private fun rule(
        id: String = "rule-one",
        priority: Int = 1,
        includeKeywords: List<String> = emptyList(),
        excludeKeywords: List<String> = emptyList(),
        keywordMatchMode: KeywordMatchMode = KeywordMatchMode.ANY,
        contentRegex: String? = null,
        templateId: String = "template-one",
    ) = AutomationRuleDefinition(
        id = id,
        name = id,
        isActive = true,
        sourceConversationId = "source-one",
        includeKeywords = includeKeywords,
        excludeKeywords = excludeKeywords,
        keywordMatchMode = keywordMatchMode,
        contentRegex = contentRegex,
        ftsLabels = listOf("FTS"),
        gsRateLabels = listOf("G/S Rate"),
        calculationInputField = CalculationInputField.FTS,
        transactionIdentificationMethod = TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT,
        calculationRuleId = "calculation-one",
        templateId = templateId,
        destinationConversationId = "destination-one",
        priority = priority,
        version = 1,
    )
}