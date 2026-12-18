package com.scrollbreaker.app.domain.usecase

import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.domain.model.ActiveLock
import com.scrollbreaker.app.domain.model.SessionState
import com.scrollbreaker.app.domain.repository.LockRepository
import com.scrollbreaker.app.domain.repository.SessionStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class TrackInstagramSessionUseCaseTest {

    private val time = FakeTimeProvider(nowElapsed = 1_000_000L, boot = 7)
    private val sessions = FakeSessionStateRepository()
    private val locks = FakeLockRepository()
    private val useCase = TrackInstagramSessionUseCase(sessions, locks, time)

    @Test
    fun `fifteen continuous minutes trigger a lock and reset the sitting`() = runTest {
        val almost = useCase(14 * 60_000L, isForeground = true)
        assertEquals(14 * 60_000L, almost.sessionMillis)
        assertFalse(almost.lockTriggered)

        val triggered = useCase(60_000L, isForeground = true)
        assertTrue(triggered.lockTriggered)
        assertNotNull(triggered.activeLock)
        assertEquals(0L, triggered.sessionMillis)
        assertEquals(0L, sessions.current().sessionMillis)
    }

    @Test
    fun `a short exit keeps the sitting`() = runTest {
        useCase(10 * 60_000L, isForeground = true)

        time.nowElapsed += 20_000L
        useCase(0L, isForeground = false)

        time.nowElapsed += 170_000L
        useCase(0L, isForeground = false)

        time.nowElapsed += 9_000L // 179 seconds since the exit was observed
        val resumed = useCase(10L, isForeground = true)

        assertEquals(10 * 60_000L + 10L, resumed.sessionMillis)
    }

    @Test
    fun `three minutes off resets the sitting`() = runTest {
        useCase(10 * 60_000L, isForeground = true)

        time.nowElapsed += 20_000L
        useCase(0L, isForeground = false)

        time.nowElapsed += 180_000L
        useCase(0L, isForeground = false)
        assertEquals(0L, sessions.current().sessionMillis)

        time.nowElapsed += 5_000L
        val resumed = useCase(5_000L, isForeground = true)
        assertEquals(5_000L, resumed.sessionMillis)
    }

    @Test
    fun `a reboot starts a clean sitting`() = runTest {
        useCase(10 * 60_000L, isForeground = true)

        time.boot = 8
        time.nowElapsed = 2_000L
        val afterBoot = useCase(0L, isForeground = false)

        assertEquals(0L, afterBoot.sessionMillis)
        assertEquals(8, sessions.current().bootCount)
    }

    @Test
    fun `an active lock blocks session accumulation`() = runTest {
        val lock = ActiveLock(
            id = 7,
            startedAtElapsed = time.nowElapsed,
            endsAtElapsed = time.nowElapsed + 900_000L,
            bootCount = time.boot,
            isFromCurrentBoot = true,
        )
        locks.setLock(lock)

        val update = useCase(30_000L, isForeground = true)

        assertEquals(0L, update.sessionMillis)
        assertEquals(lock, update.activeLock)
        assertFalse(update.lockTriggered)
    }

    @Test
    fun `reconcile completes an expired lock`() = runTest {
        locks.setLock(
            ActiveLock(
                id = 3,
                startedAtElapsed = 0,
                endsAtElapsed = time.nowElapsed - 1,
                bootCount = time.boot,
                isFromCurrentBoot = true,
            ),
        )
        ReconcileLockUseCase(locks, time)()

        assertNull(locks.activeLock())
        assertEquals(listOf(3L), locks.completedIds)
    }

    // ------------------------------------------------------------------ fakes

    private class FakeTimeProvider(
        var nowElapsed: Long,
        var boot: Int,
        private val zone: ZoneId = ZoneId.of("UTC"),
    ) : TimeProvider {
        override fun nowMillis(): Long = 1_700_000_000_000L
        override fun elapsedRealtime(): Long = nowElapsed
        override fun bootCount(): Int = boot
        override fun zone(): ZoneId = zone
    }

    private class FakeSessionStateRepository : SessionStateRepository {
        private val flow = MutableStateFlow(SessionState())
        override val state: Flow<SessionState> = flow
        override suspend fun current(): SessionState = flow.value
        override suspend fun update(
            transform: (SessionState) -> SessionState,
        ): SessionState {
            val next = transform(flow.value)
            flow.value = next
            return next
        }
    }

    private class FakeLockRepository : LockRepository {
        private val flow = MutableStateFlow<ActiveLock?>(null)
        private var nextId = 1L
        private val completed = mutableListOf<Long>()
        val completedIds: List<Long> get() = completed

        fun setLock(lock: ActiveLock?) {
            flow.value = lock
        }

        override fun observeActiveLock(): Flow<ActiveLock?> = flow
        override suspend fun activeLock(): ActiveLock? = flow.value

        override suspend fun startLock(durationMillis: Long): ActiveLock {
            flow.value?.let { return it }
            val lock = ActiveLock(
                id = nextId++,
                startedAtElapsed = 0,
                endsAtElapsed = durationMillis,
                bootCount = 0,
                isFromCurrentBoot = true,
            )
            flow.value = lock
            return lock
        }

        override suspend fun completeLock(id: Long, atWallClockMillis: Long) {
            if (flow.value?.id == id) {
                completed += id
                flow.value = null
            }
        }

        override suspend fun touchLock(id: Long, nowElapsedMillis: Long) = Unit
    }
}
