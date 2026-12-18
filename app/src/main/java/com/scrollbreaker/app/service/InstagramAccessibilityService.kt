package com.scrollbreaker.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.scrollbreaker.app.ScrollBreakerApp
import com.scrollbreaker.app.core.MonitoredApps
import com.scrollbreaker.app.di.AppContainer
import com.scrollbreaker.app.domain.model.ActiveLock
import com.scrollbreaker.app.domain.model.BreakerSettings
import com.scrollbreaker.app.domain.policy.BreakerPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Minimal accessibility service, scoped to Instagram only.
 *
 * It notices that Instagram's window is in front so the lock overlay can be brought
 * forward immediately (or the user sent Home if overlay permission is missing), and it
 * hosts the short "Why did you open Instagram?" prompt at the start of a new sitting.
 * It never retrieves window content.
 *
 * Because the service only receives Instagram events, leaving Instagram is detected
 * through UsageStats in the monitor instead.
 */
class InstagramAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var container: AppContainer
    private lateinit var intentPrompt: IntentPromptOverlay
    private var activeLock: ActiveLock? = null
    private var settings = BreakerSettings()
    private var lastPromptedAtElapsed: Long? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        container = (application as ScrollBreakerApp).container

        intentPrompt = IntentPromptOverlay(
            context = this,
            scope = scope,
            onReasonSelected = { reason ->
                scope.launch {
                    container.intentRepository.record(reason, container.timeProvider.nowMillis())
                }
            },
        )

        scope.launch {
            container.settingsRepository.settings.collect { current ->
                settings = current
                if (!current.intentPromptEnabled || !current.monitoringEnabled) {
                    intentPrompt.hide()
                }
            }
        }
        scope.launch {
            container.lockRepository.observeActiveLock().collect { lock ->
                activeLock = lock
                if (lock != null) {
                    intentPrompt.hide()
                    if (container.permissionChecker.canDrawOverlays()) {
                        LockOverlayService.start(this@InstagramAccessibilityService)
                    }
                }
            }
        }
        scope.launch {
            container.usageForegroundSignal.instagramForeground.collect { foreground ->
                if (!foreground) intentPrompt.hide()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!::container.isInitialized) return
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (event.packageName?.toString() != MonitoredApps.INSTAGRAM) return

        if (activeLock != null) {
            if (container.permissionChecker.canDrawOverlays()) {
                LockOverlayService.start(this)
            } else {
                // Without an overlay there is still one honest fallback: leave Instagram.
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        } else {
            maybeShowIntentPrompt()
        }
    }

    /**
     * One prompt per new sitting. A brief app switch keeps the persisted sitting
     * above the "fresh" threshold and the debounce blocks repeats; after the 3-minute
     * reset the session is back at zero, so reopening prompts again.
     */
    private fun maybeShowIntentPrompt() {
        if (!settings.intentPromptEnabled || !settings.monitoringEnabled) return

        val now = container.timeProvider.elapsedRealtime()
        val lastPrompt = lastPromptedAtElapsed
        if (lastPrompt != null && now - lastPrompt < PROMPT_DEBOUNCE_MILLIS) return

        scope.launch {
            if (container.lockRepository.activeLock() != null) return@launch
            val session = container.sessionStateRepository.current()
            val offLongEnough = session.instagramOffSinceElapsed?.let { offSince ->
                now - offSince >= BreakerPolicy.SESSION_RESET_GRACE_MILLIS
            } == true
            if (session.sessionMillis > PROMPT_SESSION_FRESH_MILLIS && !offLongEnough) {
                return@launch
            }
            lastPromptedAtElapsed = now
            intentPrompt.show()
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (::intentPrompt.isInitialized) intentPrompt.hide()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val PROMPT_DEBOUNCE_MILLIS = 180_000L
        const val PROMPT_SESSION_FRESH_MILLIS = 15_000L
    }
}
