package com.scrollbreaker.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Test

class BreakerPolicyTest {

    @Test
    fun `one continuous sitting lasts fifteen minutes`() {
        assertEquals(900_000L, BreakerPolicy.SESSION_LIMIT_MILLIS)
    }

    @Test
    fun `a lock lasts fifteen minutes`() {
        assertEquals(900_000L, BreakerPolicy.LOCK_MILLIS)
    }

    @Test
    fun `leaving Instagram for thirty seconds resets the sitting`() {
        assertEquals(30_000L, BreakerPolicy.SESSION_RESET_GRACE_MILLIS)
    }
}
