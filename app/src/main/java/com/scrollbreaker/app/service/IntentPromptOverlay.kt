package com.scrollbreaker.app.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.scrollbreaker.app.domain.model.IntentReason
import com.scrollbreaker.app.ui.intent.IntentPromptCard
import com.scrollbreaker.app.ui.theme.ScrollBreakerTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A small accessibility overlay for the intent prompt.
 *
 * This is intentionally NOT the lock overlay: the card is non-focusable and
 * non-touch-modal so touches outside the card still reach Instagram. It is hosted by
 * the accessibility service, which is allowed to use TYPE_ACCESSIBILITY_OVERLAY
 * without the broader SYSTEM_ALERT_WINDOW permission.
 */
class IntentPromptOverlay(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onReasonSelected: (IntentReason) -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var view: ComposeView? = null
    private var owner: OverlayLifecycleOwner? = null
    private var dismissJob: Job? = null

    fun show() {
        if (view != null) {
            scheduleDismiss()
            return
        }

        val owner = OverlayLifecycleOwner().apply {
            onCreate()
            onStart()
            onResume()
        }
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            filterTouchesWhenObscured = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
            }
            setContent {
                ScrollBreakerTheme {
                    IntentPromptCard(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        onReason = { reason ->
                            hide()
                            onReasonSelected(reason)
                        },
                        onDismiss = ::hide,
                    )
                }
            }
        }

        try {
            windowManager.addView(composeView, layoutParams())
        } catch (error: Exception) {
            Log.w(TAG, "Unable to show the intent prompt", error)
            owner.onPause()
            owner.onStop()
            owner.onDestroy()
            return
        }
        view = composeView
        this.owner = owner
        scheduleDismiss()
    }

    fun hide() {
        dismissJob?.cancel()
        dismissJob = null
        val current = view ?: return
        view = null
        try {
            windowManager.removeViewImmediate(current)
        } catch (_: IllegalArgumentException) {
            // Already detached.
        }
        owner?.let {
            it.onPause()
            it.onStop()
            it.onDestroy()
        }
        owner = null
    }

    private fun scheduleDismiss() {
        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(AUTO_DISMISS_MILLIS)
            hide()
        }
    }

    private fun layoutParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Deliberately non-focusable and touch-modal-free: this is a hint card,
            // not a lock. Touches outside it must keep working on Instagram.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    private companion object {
        const val TAG = "IntentPromptOverlay"
        const val AUTO_DISMISS_MILLIS = 10_000L
    }
}
