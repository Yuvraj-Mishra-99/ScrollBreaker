package com.scrollbreaker.app.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class ComputeOpportunityCostUseCaseTest {

    private val useCase = ComputeOpportunityCostUseCase()

    @Test
    fun `105 minutes converts to expected equivalents`() {
        val cost = useCase(105 * 60L)
        assertEquals(105, cost.minutes)
        assertEquals(42, cost.bookPages) // 105 / 2.5
        assertEquals(525, cost.reels) // 12 seconds each
        assertEquals(4, cost.focusBlocks) // 25-minute blocks
    }

    @Test
    fun `sub-minute usage floors to zero minutes`() {
        val cost = useCase(59)
        assertEquals(0, cost.minutes)
        assertEquals(0, cost.bookPages)
        assertEquals(0, cost.reels)
    }

    @Test
    fun `negative values are treated as zero`() {
        assertEquals(0, useCase(-500).minutes)
    }
}
