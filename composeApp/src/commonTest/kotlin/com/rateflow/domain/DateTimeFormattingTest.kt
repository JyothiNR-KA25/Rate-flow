package com.rateflow.domain

import com.rateflow.domain.format.formatEpochDate
import com.rateflow.domain.format.formatEpochMillisForDisplay
import com.rateflow.domain.format.formatEpochTime
import kotlin.test.Test
import kotlin.test.assertTrue

class DateTimeFormattingTest {
    @Test
    fun formatsEpochWithConsistentDateTimeShapes() {
        val epochMillis = 1_734_500_000_123L

        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2}").matches(formatEpochDate(epochMillis)))
        assertTrue(Regex("\\d{2}:\\d{2}:\\d{2}").matches(formatEpochTime(epochMillis)))
        assertTrue(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}").matches(formatEpochMillisForDisplay(epochMillis)))
    }
}
