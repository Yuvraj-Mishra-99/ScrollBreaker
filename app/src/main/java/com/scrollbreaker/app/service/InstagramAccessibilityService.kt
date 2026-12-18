package com.scrollbreaker.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.scrollbreaker.app.ScrollBreakerApp
import com.scrollbreaker.app.core.MonitoredApps
import com.scrollbreaker.app.di.AppContainer
import com.scrollbreaker.app.domain.model.ActiveLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Minimal accessibility service, scoped to Instagram only.
 *
 * It is used for one thing: noticing that Instagram's window is in front so the lock
 * overlay can be brought forward immediately (or the user sent Home if overlay
 * permission is missing). It never retrieves window content.
 *
 * Because the service only receives Instagram events, leaving Instagram is detected
 * through UsageStats in the monitor instead.
 */
class InstagramAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var container: AppContainer
    private var activeLock: ActiveLock? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        container = (application as ScrollBreakerApp).container
        scope.launch {
            container.lockRepository.observeActiveLock().collect { lock ->
                activeLock = lock
                if (lock != null && container.permissionChecker.canDrawOverlays()) {
                    LockOverlayService.start(this@InstagramAccessibilityService)
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!::container.isInitialized) return
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (event.packageName?.toString() != MonitoredApps.INSTAGRAM) return
        if (activeLock == null) return

        if (container.permissionChecker.canDrawOverlays()) {
            LockOverlayService.start(this)
        } else {
            // Without an overlay there is still one honest fallback: leave Instagram.
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
