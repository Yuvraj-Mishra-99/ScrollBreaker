package com.scrollbreaker.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.scrollbreaker.app.ScrollBreakerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores protection after a reboot or app update.
 *
 * Any cooldown that was active before the reboot is re-based onto the new boot's
 * monotonic clock (using the last persisted remaining time) and its overlay service is
 * restarted. The receiver is not exported: Android still delivers the protected system
 * broadcasts, while other apps cannot.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val container = (context.applicationContext as ScrollBreakerApp).container
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val restoredLock = container.restoreLockAfterBootUseCase()
                if (restoredLock != null) {
                    LockOverlayService.start(context)
                }
                if (container.settingsRepository.current().monitoringEnabled &&
                    container.permissionChecker.hasUsageAccess()
                ) {
                    container.monitoringServiceManager.start()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
