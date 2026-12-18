package com.rateflow.domain.template

import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.TemplateResult

interface TemplateEngine {
    fun validate(template: MessageTemplate): TemplateResult
    fun render(template: MessageTemplate, values: Map<String, String>): TemplateResult
}

class DeterministicTemplateEngine(
    private val allowedVariables: Set<String> = setOf(
        "fts",
        "gs_rate",
        "transaction_type",
        "adjusted_rate",
        "buy_rate",
        "sell_rate",
        "source_name",
        "date",
        "time",
    ),
) : TemplateEngine {
    private val variablePattern = Regex("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*\\}\\}|\\{\\s*([a-zA-Z0-9_]+)\\s*\\}")

    override fun validate(template: MessageTemplate): TemplateResult {
        val issues = mutableListOf<ProcessingIssue>()
        if (template.content.isBlank()) {
            issues += ProcessingIssue("EMPTY_TEMPLATE", "Template content cannot be empty.")
        }
        if (!template.isActive) {
            issues += ProcessingIssue("INACTIVE_TEMPLATE", "Template is not active.")
        }

        variablePattern.findAll(template.content).forEach { match ->
            val variable = variableName(match)
            if (variable == "original_message") {
                issues += ProcessingIssue(
                    "FORBIDDEN_VARIABLE",
                    "The original incoming message cannot be inserted into generated content.",
                )
            } else if (variable !in allowedVariables) {
                issues += ProcessingIssue("UNKNOWN_VARIABLE", "Unknown template variable: $variable")
            }
        }
        return TemplateResult(if (issues.isEmpty()) template.content else null, issues.distinctBy { it.code })
    }

    override fun render(template: MessageTemplate, values: Map<String, String>): TemplateResult {
        val validation = validate(template)
        if (!validation.isValid) return validation

        val normalizedValues = values.mapKeys { (key, _) -> key.lowercase() }
        val issues = mutableListOf<ProcessingIssue>()
        val rendered = variablePattern.replace(template.content) { match ->
            val variable = variableName(match)
            normalizedValues[variable] ?: run {
                issues += ProcessingIssue("UNRESOLVED_VARIABLE", "No value was supplied for $variable.")
                match.value
            }
        }
        return TemplateResult(if (issues.isEmpty()) rendered else null, issues.distinctBy { it.message })
    }

    private fun variableName(match: MatchResult): String =
        (match.groupValues[1].ifBlank { match.groupValues[2] }).trim().lowercase()
}