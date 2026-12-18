package com.scrollbreaker.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class IntentDaySummaryTest {

    @Test
    fun `ranked sorts by count and hides empty reasons`() {
        val summary = IntentDaySummary(
            total = 12,
            counts = mapOf(
                IntentReason.JUST_BORED to 8,
                IntentReason.CHECK_DM to 3,
                IntentReason.POST_SOMETHING to 1,
            ),
        )

        assertEquals(
            listOf(
                IntentReason.JUST_BORED to 8,
                IntentReason.CHECK_DM to 3,
                IntentReason.POST_SOMETHING to 1,
            ),
            summary.ranked(),
        )
    }

    @Test
    fun `storage keys round-trip`() {
        IntentReason.entries.forEach { reason ->
            assertEquals(reason, IntentReason.fromStorageKey(reason.storageKey))
        }
        assertEquals(null, IntentReason.fromStorageKey("not_a_reason"))
    }
}
