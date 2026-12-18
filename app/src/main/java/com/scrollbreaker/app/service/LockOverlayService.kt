package com.scrollbreaker.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.scrollbreaker.app.ScrollBreakerApp
import com.scrollbreaker.app.di.AppContainer
import com.scrollbreaker.app.domain.model.ActiveLock
import com.scrollbreaker.app.ui.lock.LockNudges
import com.scrollbreaker.app.ui.lock.LockOverlayScreen
import com.scrollbreaker.app.ui.lock.LockUiState
import com.scrollbreaker.app.ui.theme.ScrollBreakerTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Hosts the full-screen Compose lock in a WindowManager overlay and drives its
 * countdown on the monotonic clock. The overlay is attached only while Instagram is
 * in front; the lock stays armed if the user goes Home.
 *
 * The window is deliberately focusable and touch-modal (neither
 * FLAG_NOT_FOCUSABLE nor FLAG_NOT_TOUCH_MODAL is set), so touches cannot fall through
 * to Instagram, and back is swallowed. The root view also filters obscured touches and
 * is marked as accessibility-sensitive.
 */
class LockOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var container: AppContainer
    private lateinit var windowManager: WindowManager

    private var overlayView: ComposeView? = null
    private var overlayOwner: OverlayLifecycleOwner? = null

    private var currentLock: ActiveLock? = null
    private var usageForeground = false

    private var completing = false
    private var lastNotificationAt = 0L
    private var lastTouchAt = 0L
    private var lastWidgetAt = 0L
    private var overlayPermissionNotified = false

    private val uiState = MutableStateFlow(LockUiState())

    override fun onCreate() {
        super.onCreate()
        container = (application as ScrollBreakerApp).container
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        container.notificationHelper.createChannels()
        startForeground(
            NotificationHelper.LOCK_SERVICE_ID,
            container.notificationHelper.lockServiceNotification(remainingMillis = null),
        )
        observeSources()
        startTicker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        hideOverlay()
        scope.cancel()
        super.onDestroy()
    }

    private fun observeSources() {
        scope.launch {
            combine(
                container.lockRepository.observeActiveLock(),
                container.usageForegroundSignal.instagramForeground,
            ) { lock, usageFg -> lock to usageFg }
                .collect { (lock, usageFg) ->
                    currentLock = lock
                    usageForeground = usageFg

                    if (lock == null) {
                        if (!completing) stopSelf()
                        return@collect
                    }
                    refreshUi(container.timeProvider.elapsedRealtime())
                    syncOverlayVisibility()
                }
        }
    }

    private fun startTicker() {
        scope.launch {
            while (isActive) {
                delay(TICK_MILLIS)
                onTick(container.timeProvider.elapsedRealtime())
            }
        }
    }

    private fun onTick(nowElapsed: Long) {
        val lock = currentLock ?: return
        val remaining = lock.remainingMillis(nowElapsed)

        if (remaining == 0L) {
            finishLock(lock.id)
            return
        }

        refreshUi(nowElapsed)
        syncOverlayVisibility()

        // Keep the persisted remaining time fresh so a reboot can resume the lock
        // without trusting the wall clock.
        if (nowElapsed - lastTouchAt >= TOUCH_INTERVAL_MILLIS) {
            lastTouchAt = nowElapsed
            scope.launch { container.lockRepository.touchLock(lock.id, nowElapsed) }
        }

        if (nowElapsed - lastNotificationAt > 30_000L) {
            lastNotificationAt = nowElapsed
            container.notificationHelper.updateLockNotification(remaining)
        }

        if (nowElapsed - lastWidgetAt >= 15_000L) {
            lastWidgetAt = nowElapsed
            scope.launch { container.widgetUpdater.updateAll() }
        }
    }

    private fun refreshUi(nowElapsed: Long) {
        val lock = currentLock ?: return
        uiState.value = LockUiState(
            remainingMillis = lock.remainingMillis(nowElapsed),
            totalMillis = lock.totalMillis(),
            nudge = LockNudges.forTimestamp(nowElapsed),
        )
    }

    private fun syncOverlayVisibility() {
        if (currentLock == null) {
            hideOverlay()
            return
        }
        // Accessibility is scoped to Instagram, so UsageStats is the authoritative
        // foreground signal here. It is refreshed every second while locked.
        if (usageForeground) showOverlay() else hideOverlay()
    }

    private fun showOverlay() {
        if (overlayView != null) return
        if (!Settings.canDrawOverlays(this)) {
            if (!overlayPermissionNotified) {
                overlayPermissionNotified = true
                container.notificationHelper.showOverlayRequired()
            }
            return
        }
        overlayPermissionNotified = false

        val owner = OverlayLifecycleOwner().apply {
            onCreate()
            onStart()
            onResume()
        }
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)

            isFocusableInTouchMode = true
            requestFocus()
            // Tapjacking defence: drop touches obscured by another window. On
            // Android 14+ this also marks the view as accessibility-sensitive, and we
            // set the flag explicitly for clarity.
            filterTouchesWhenObscured = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
            }

            setOnKeyListener { _, keyCode, _ -> keyCode == KeyEvent.KEYCODE_BACK }
            setContent {
                ScrollBreakerTheme {
                    val state by uiState.collectAsState()
                    LockOverlayScreen(state = state)
                }
            }
        }

        try {
            windowManager.addView(view, overlayWindowParams())
        } catch (error: Exception) {
            Log.e(TAG, "Unable to attach the lock overlay", error)
            owner.onPause()
            owner.onStop()
            owner.onDestroy()
            return
        }
        view.requestFocus()
        overlayView = view
        overlayOwner = owner
    }

    private fun hideOverlay() {
        val view = overlayView ?: return
        overlayView = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Overlay already detached", error)
        }
        overlayOwner?.let { owner ->
            owner.onPause()
            owner.onStop()
            owner.onDestroy()
        }
        overlayOwner = null
    }

    private fun overlayWindowParams(): WindowManager.LayoutParams {
        // Intentionally no FLAG_NOT_FOCUSABLE and no FLAG_NOT_TOUCH_MODAL: the lock
        // must own focus and consume every touch while it is visible.
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun finishLock(lockId: Long) {
        if (completing) return
        completing = true
        hideOverlay()
        scope.launch {
            try {
                container.lockRepository.completeLock(
                    id = lockId,
                    atWallClockMillis = container.timeProvider.nowMillis(),
                )
            } finally {
                stopSelf()
            }
        }
    }

    companion object {
        private const val TAG = "LockOverlayService"
        private const val TICK_MILLIS = 250L
        private const val TOUCH_INTERVAL_MILLIS = 5_000L

        /** Returns false when Android refuses a background foreground-service start. */
        fun start(context: Context): Boolean = try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, LockOverlayService::class.java),
            )
            true
        } catch (error: Exception) {
            Log.w(TAG, "Unable to start the lock overlay service", error)
            false
        }
    }
}
