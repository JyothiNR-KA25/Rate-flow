package com.rateflow.domain.format

import com.rateflow.domain.model.FixedDecimal

fun formatDecimalForMessage(value: FixedDecimal, useGrouping: Boolean): String {
    val plain = value.toPlainString()
    if (!useGrouping) return plain
    val negative = plain.startsWith('-')
    val unsigned = plain.removePrefix("-")
    val parts = unsigned.split('.', limit = 2)
    val groupedWhole = parts[0]
        .reversed()
        .chunked(3)
        .joinToString(",")
        .reversed()
    val formatted = if (parts.size == 2) "$groupedWhole.${parts[1]}" else groupedWhole
    return if (negative) "-$formatted" else formatted
}