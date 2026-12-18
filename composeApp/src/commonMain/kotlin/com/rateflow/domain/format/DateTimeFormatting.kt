package com.rateflow.domain.format

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

fun formatEpochMillisForDisplay(epochMillis: Long): String {
    val localDateTime = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return buildString {
        append(localDateTime.date.year.toString().padStart(4, '0'))
        append('-')
        append(localDateTime.date.monthNumber.toString().padStart(2, '0'))
        append('-')
        append(localDateTime.date.dayOfMonth.toString().padStart(2, '0'))
        append(' ')
        append(localDateTime.hour.toString().padStart(2, '0'))
        append(':')
        append(localDateTime.minute.toString().padStart(2, '0'))
        append(':')
        append(localDateTime.second.toString().padStart(2, '0'))
    }
}

fun formatEpochDate(epochMillis: Long): String {
    val localDateTime = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return buildString {
        append(localDateTime.date.year.toString().padStart(4, '0'))
        append('-')
        append(localDateTime.date.monthNumber.toString().padStart(2, '0'))
        append('-')
        append(localDateTime.date.dayOfMonth.toString().padStart(2, '0'))
    }
}

fun formatEpochTime(epochMillis: Long): String {
    val localDateTime = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return buildString {
        append(localDateTime.hour.toString().padStart(2, '0'))
        append(':')
        append(localDateTime.minute.toString().padStart(2, '0'))
        append(':')
        append(localDateTime.second.toString().padStart(2, '0'))
    }
}
