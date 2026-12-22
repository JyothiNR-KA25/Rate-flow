package com.rateflow.domain.parser

import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.ParseResult
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.TransactionType

fun interface RateParser {
    fun parse(content: String): ParseResult
}

fun interface TransactionIdentifier {
    fun identify(content: String): TransactionType
}

class ExplicitKeywordTransactionIdentifier : TransactionIdentifier {
    private val buyPattern = Regex("\\bBUY\\b", RegexOption.IGNORE_CASE)
    private val sellPattern = Regex("\\bSELL\\b", RegexOption.IGNORE_CASE)

    override fun identify(content: String): TransactionType {
        val hasBuy = buyPattern.containsMatchIn(content)
        val hasSell = sellPattern.containsMatchIn(content)
        return when {
            hasBuy && hasSell -> TransactionType.AMBIGUOUS
            hasBuy -> TransactionType.BUY
            hasSell -> TransactionType.SELL
            else -> TransactionType.UNKNOWN
        }
    }
}

class DeterministicRateParser(
    private val ftsLabels: List<String> = listOf("FTS"),
    private val gsRateLabels: List<String> = listOf("G/S Rate"),
    private val transactionIdentifier: TransactionIdentifier = ExplicitKeywordTransactionIdentifier(),
) : RateParser {
    private val numericToken = "([+-]?(?:\\d{1,3}(?:,\\d{2,3})+|\\d+)(?:\\.\\d+)?)"
    private val fieldSeparator = "(?:\\s|[^\\p{L}\\p{N}+\\-]|-(?=\\s))*"
    private val tokenBoundary = "(?![\\p{L}\\p{N}]|[,.]\\s*[,.\\d])"
    private val ftsLabel = labelAlternation(ftsLabels, "FTS")
    private val gsRateLabel = labelAlternation(gsRateLabels, "G/S Rate")
    private val ftsLabelPattern = Regex("(?i)$ftsLabel")
    private val ftsValuePattern = Regex("(?i)$ftsLabel$fieldSeparator$numericToken$tokenBoundary")
    private val gsRateLabelPattern = Regex("(?i)$gsRateLabel")
    private val gsRateValuePattern = Regex("(?i)$gsRateLabel$fieldSeparator$numericToken$tokenBoundary")

    override fun parse(content: String): ParseResult {
        val issues = mutableListOf<ProcessingIssue>()
        val normalized = content.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) {
            issues += ProcessingIssue("EMPTY_CONTENT", "Notification content is empty.")
        }
        if (normalized.endsWith("...") || normalized.endsWith("…")) {
            issues += ProcessingIssue("INCOMPLETE_CONTENT", "Notification content appears truncated.")
        }

        val fts = parseField(
            "FTS",
            ftsLabelPattern.findAll(normalized).toList(),
            ftsValuePattern.findAll(normalized).toList(),
            "MISSING_FTS",
            "MULTIPLE_FTS",
            "INVALID_FTS",
            issues,
        )
        val gsRate = parseField(
            "G/S Rate",
            gsRateLabelPattern.findAll(normalized).toList(),
            gsRateValuePattern.findAll(normalized).toList(),
            "MISSING_GS_RATE",
            "MULTIPLE_GS_RATE",
            "INVALID_GS_RATE",
            issues,
        )

        val transactionType = transactionIdentifier.identify(normalized)
        when (transactionType) {
            TransactionType.UNKNOWN -> issues += ProcessingIssue(
                "UNKNOWN_TRANSACTION",
                "The transaction type is missing.",
            )
            TransactionType.AMBIGUOUS -> issues += ProcessingIssue(
                "AMBIGUOUS_TRANSACTION",
                "Both BUY and SELL transaction markers were found.",
            )
            else -> Unit
        }

        return ParseResult(
            fts = fts,
            gsRate = gsRate,
            transactionType = transactionType,
            fields = buildMap {
                fts?.let { put("fts", it.toPlainString()) }
                gsRate?.let { put("gs_rate", it.toPlainString()) }
                put("transaction_type", transactionType.name)
            },
            issues = issues,
            parserRuleVersion = "deterministic-parser-v4",
        )
    }

    private fun parseField(
        displayName: String,
        labelMatches: List<MatchResult>,
        valueMatches: List<MatchResult>,
        missingCode: String,
        multipleCode: String,
        invalidCode: String,
        issues: MutableList<ProcessingIssue>,
    ): FixedDecimal? {
        if (labelMatches.isEmpty()) {
            issues += ProcessingIssue(missingCode, "$displayName is missing.")
            return null
        }
        if (labelMatches.size > 1) {
            issues += ProcessingIssue(multipleCode, "Multiple $displayName values were found.")
            return null
        }
        if (valueMatches.size != 1) {
            issues += ProcessingIssue(invalidCode, "$displayName is not a valid number.")
            return null
        }

        val normalized = valueMatches.single().groupValues[1].replace(",", "")
        return runCatching { FixedDecimal.parse(normalized) }
            .getOrElse {
                issues += ProcessingIssue(invalidCode, "$displayName is not a valid number.")
                null
            }
    }

    private fun labelAlternation(labels: List<String>, defaultLabel: String): String {
        val normalized = labels.filter { it.isNotBlank() }.ifEmpty { listOf(defaultLabel) }
        val choices = normalized
            .sortedByDescending { it.length }
            .joinToString("|") { label ->
                label.trim()
                    .split(Regex("\\s+"))
                    .joinToString("\\s*") { token -> Regex.escape(token) }
            }
        return "\\b(?:$choices)\\b"
    }
}