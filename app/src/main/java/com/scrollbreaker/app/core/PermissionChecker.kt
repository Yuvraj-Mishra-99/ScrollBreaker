package com.scrollbreaker.app.core

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat

/**
 * Immutable snapshot of the special/runtime permissions ScrollBreaker cares about.
 * UI reads this on resume instead of polling Android APIs during composition.
 */
data class PermissionSnapshot(
    val usageAccess: Boolean = false,
    val overlay: Boolean = false,
    val accessibility: Boolean = false,
    val notifications: Boolean = false,
    val batteryOptimizationExempt: Boolean = false,
) {
    val grantedCount: Int
        get() = listOf(
            usageAccess,
            overlay,
            accessibility,
            notifications,
            batteryOptimizationExempt,
        ).count { it }

    val totalCount: Int get() = 5

    /** The three permissions without which the circuit breaker cannot be enforced. */
    val enforcementReady: Boolean get() = usageAccess && overlay && accessibility
}

class PermissionChecker(
    private val context: Context,
    private val accessibilityServiceClass: Class<out AccessibilityService>,
) {
    private val accessibilityComponent = ComponentName(context, accessibilityServiceClass)

    fun snapshot(): PermissionSnapshot = PermissionSnapshot(
        usageAccess = hasUsageAccess(),
        overlay = canDrawOverlays(),
        accessibility = isAccessibilityEnabled(),
        notifications = hasNotificationPermission(),
        batteryOptimizationExempt = isBatteryOptimizationExempt(),
    )

    @Suppress("DEPRECATION") // checkOpNoThrow is the only option below Android 10.
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun isAccessibilityEnabled(): Boolean {
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
        return manager
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info -> ComponentName.unflattenFromString(info.id) == accessibilityComponent }
    }

    fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun isBatteryOptimizationExempt(): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }
}
