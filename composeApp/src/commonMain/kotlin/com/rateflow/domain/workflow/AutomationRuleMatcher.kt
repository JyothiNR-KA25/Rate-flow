package com.rateflow.domain.workflow

import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.ProcessingIssue

data class AutomationRuleSelection(
    val selectedRule: AutomationRuleDefinition?,
    val matchedRules: List<AutomationRuleDefinition>,
    val issues: List<ProcessingIssue>,
)

class AutomationRuleMatcher {
    fun select(
        rules: List<AutomationRuleDefinition>,
        conversationId: String?,
        content: String,
    ): AutomationRuleSelection {
        val issues = mutableListOf<ProcessingIssue>()
        val matched = rules
            .filter { it.isActive }
            .filter { rule -> rule.sourceConversationId == null || rule.sourceConversationId == conversationId }
            .filter { rule -> keywordConditionsMatch(rule, content) }
            .filter { rule -> regexConditionMatches(rule, content, issues) }
            .sortedWith(compareByDescending<AutomationRuleDefinition> { it.priority }.thenBy { it.id })

        if (matched.isEmpty()) {
            if (issues.none { it.code == "AUTOMATION_RULE_REGEX_INVALID" }) {
                issues += ProcessingIssue("AUTOMATION_RULE_NOT_MATCHED", "No active automation rule matched this notification.")
            }
            return AutomationRuleSelection(null, emptyList(), issues)
        }

        val highestPriority = matched.first().priority
        val highest = matched.filter { it.priority == highestPriority }
        val configurations = highest.map { it.routingSignature() }.distinct()
        if (configurations.size > 1) {
            issues += ProcessingIssue(
                "AUTOMATION_RULE_CONFLICT",
                "Multiple highest-priority automation rules matched with conflicting processing configuration.",
            )
            return AutomationRuleSelection(null, highest, issues)
        }

        return AutomationRuleSelection(highest.first(), matched, issues)
    }

    fun validateRegex(pattern: String?): ProcessingIssue? {
        if (pattern.isNullOrBlank()) return null
        if (pattern.length > MAX_REGEX_LENGTH) {
            return ProcessingIssue("AUTOMATION_RULE_REGEX_INVALID", "Rule regex exceeds $MAX_REGEX_LENGTH characters.")
        }
        if (advancedGroupPattern.containsMatchIn(pattern)) {
            return ProcessingIssue("AUTOMATION_RULE_REGEX_INVALID", "Lookarounds and special regex groups are not allowed.")
        }
        if (backReferencePattern.containsMatchIn(pattern)) {
            return ProcessingIssue("AUTOMATION_RULE_REGEX_INVALID", "Regex backreferences are not allowed.")
        }
        if (nestedQuantifierPattern.containsMatchIn(pattern)) {
            return ProcessingIssue("AUTOMATION_RULE_REGEX_INVALID", "Nested regex quantifiers are not allowed.")
        }
        return runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }
            .exceptionOrNull()
            ?.let { ProcessingIssue("AUTOMATION_RULE_REGEX_INVALID", "Rule regex is invalid: ${it.message.orEmpty()}") }
    }

    private fun keywordConditionsMatch(rule: AutomationRuleDefinition, content: String): Boolean {
        val included = rule.includeKeywords.filter { it.isNotBlank() }
        val includeMatches = when {
            included.isEmpty() -> true
            rule.keywordMatchMode == KeywordMatchMode.ALL -> included.all { content.contains(it, ignoreCase = true) }
            else -> included.any { content.contains(it, ignoreCase = true) }
        }
        val excluded = rule.excludeKeywords.filter { it.isNotBlank() }
        return includeMatches && excluded.none { content.contains(it, ignoreCase = true) }
    }

    private fun regexConditionMatches(
        rule: AutomationRuleDefinition,
        content: String,
        issues: MutableList<ProcessingIssue>,
    ): Boolean {
        val issue = validateRegex(rule.contentRegex)
        if (issue != null) {
            issues += issue
            return false
        }
        val pattern = rule.contentRegex?.takeIf { it.isNotBlank() } ?: return true
        return Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(content)
    }

    private fun AutomationRuleDefinition.routingSignature(): List<Any?> = listOf(
        ftsLabels,
        gsRateLabels,
        calculationInputField,
        transactionIdentificationMethod,
        calculationRuleId,
        templateId,
        destinationConversationId,
        stripTokens,
        minimumInputValue,
        maximumInputValue,
    )

    private companion object {
        const val MAX_REGEX_LENGTH = 256
        val advancedGroupPattern = Regex("\\(\\?")
        val backReferencePattern = Regex("\\\\[1-9]")
        val nestedQuantifierPattern = Regex("\\([^)]*[+*][^)]*\\)\\s*(?:[+*]|\\{)")
    }
}