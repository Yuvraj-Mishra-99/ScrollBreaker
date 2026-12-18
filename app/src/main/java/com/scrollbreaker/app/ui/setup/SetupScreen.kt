package com.scrollbreaker.app.ui.setup

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.scrollbreaker.app.BuildConfig
import com.scrollbreaker.app.di.AppContainer
import com.scrollbreaker.app.domain.model.SessionState
import com.scrollbreaker.app.service.LockOverlayService
import com.scrollbreaker.app.ui.theme.AcidGreen
import com.scrollbreaker.app.ui.theme.Bone
import com.scrollbreaker.app.ui.theme.Sage
import com.scrollbreaker.app.ui.theme.WarmAmber
import kotlinx.coroutines.launch

/**
 * Permission walkthrough. Android has no single "grant everything" dialog, so each
 * capability gets its own card with the exact settings destination and the reason.
 */
@Composable
fun SetupScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val checker = container.permissionChecker
    var snapshot by remember { mutableStateOf(checker.snapshot()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) snapshot = checker.snapshot()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { snapshot = checker.snapshot() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { SetupHeader(onBack) }
        item { IntroCard() }

        item {
            PermissionCard(
                icon = Icons.Rounded.Insights,
                title = "Usage access",
                granted = snapshot.usageAccess,
                description = "Required. Android's UsageStats API is how Instagram foreground time is measured. Settings → Apps → Special app access → Usage access → ScrollBreaker.",
                actionLabel = if (snapshot.usageAccess) "Open settings" else "Grant usage access",
                onAction = {
                    openSettings(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                },
            )
        }

        item {
            PermissionCard(
                icon = Icons.Rounded.Layers,
                title = "Display over other apps",
                granted = snapshot.overlay,
                description = "Required. Draws the full-screen lock on top of Instagram. Without it, the accessibility fallback can only send you home.",
                actionLabel = if (snapshot.overlay) "Open settings" else "Allow overlay",
                onAction = {
                    openSettings(
                        context,
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
            )
        }

        item {
            PermissionCard(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility service",
                granted = snapshot.accessibility,
                description = "Required for instant detection of Instagram opening and closing. ScrollBreaker only reads the foreground package name - never screen content, text, or keystrokes.",
                actionLabel = if (snapshot.accessibility) "Open settings" else "Enable service",
                onAction = {
                    openSettings(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
            )
        }

        item {
            PermissionCard(
                icon = Icons.Rounded.Notifications,
                title = "Notifications",
                granted = snapshot.notifications,
                description = "For the 5-minute warning and the ongoing protection notice. Tracking still works without it, but you lose the warning.",
                actionLabel = if (snapshot.notifications) "Manage" else "Allow notifications",
                onAction = {
                    if (!snapshot.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openSettings(
                            context,
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }
                },
            )
        }

        item {
            PermissionCard(
                icon = Icons.Rounded.BatteryFull,
                title = "Battery optimization",
                granted = snapshot.batteryOptimizationExempt,
                description = "Recommended. Aggressive OEM battery managers will kill the monitor otherwise. Choose \"Unrestricted\" for ScrollBreaker.",
                actionLabel = if (snapshot.batteryOptimizationExempt) "Manage" else "Allow background",
                onAction = {
                    openSettings(
                        context,
                        Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}"),
                        ),
                        fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                    )
                },
            )
        }

        if (BuildConfig.DEBUG) {
            item { DebugCard(container) }
        }

        item { PrivacyFooter() }
    }
}

@Composable
private fun SetupHeader(onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = Bone)
        }
        Spacer(Modifier.width(4.dp))
        Column {
            Text(
                text = "Protection setup",
                style = MaterialTheme.typography.titleLarge,
                color = Bone,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Five switches between you and the doomscroll",
                style = MaterialTheme.typography.bodySmall,
                color = Sage,
            )
        }
    }
}

@Composable
private fun IntroCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AcidGreen.copy(alpha = 0.07f)),
        border = BorderStroke(1.dp, AcidGreen.copy(alpha = 0.20f)),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Why so many permissions?",
                style = MaterialTheme.typography.titleMedium,
                color = Bone,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "ScrollBreaker has no account and no server. Android makes each capability a separate switch: measuring Instagram, drawing the lock, noticing when Instagram opens, warning you, and keeping the monitor alive. Grant only what you want to use.",
                style = MaterialTheme.typography.bodySmall,
                color = Sage,
            )
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val accent = if (granted) AcidGreen else WarmAmber
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Bone,
                    )
                    Text(
                        text = if (granted) "Granted" else "Not granted",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                    )
                }
                if (granted) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AcidGreen)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = Sage,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(
                    1.dp,
                    if (granted) MaterialTheme.colorScheme.outlineVariant else AcidGreen.copy(alpha = 0.4f),
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (granted) Sage else AcidGreen,
                ),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun DebugCard(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = WarmAmber.copy(alpha = 0.06f)),
        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.25f)),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Developer tools",
                style = MaterialTheme.typography.titleSmall,
                color = WarmAmber,
            )
            Text(
                text = "Debug builds only. The test lock appears when Instagram is in front.",
                style = MaterialTheme.typography.bodySmall,
                color = Sage,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        container.lockRepository.startLock(durationMillis = 60_000L)
                        LockOverlayService.start(context)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmAmber),
            ) {
                Text("Trigger a 1-minute test lock")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        container.sessionStateRepository.update { SessionState() }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Sage),
            ) {
                Text("Reset continuous session")
            }
        }
    }
}

@Composable
private fun PrivacyFooter() {
    Text(
        text = "Everything stays on this device. ScrollBreaker has no internet permission, no analytics, and no account.",
        modifier = Modifier.padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = Sage,
        textAlign = TextAlign.Center,
    )
}

private fun openSettings(context: Context, intent: Intent, fallback: Intent? = null) {
    val flags = Intent.FLAG_ACTIVITY_NEW_TASK
    try {
        context.startActivity(intent.addFlags(flags))
    } catch (_: ActivityNotFoundException) {
        fallback?.let {
            try {
                context.startActivity(it.addFlags(flags))
            } catch (_: ActivityNotFoundException) {
                // No matching settings screen on this OEM; the card text still explains where to go.
            }
        }
    } catch (_: SecurityException) {
        // Some OEMs guard battery/overlay screens more tightly than AOSP. The card copy
        // remains actionable as manual instructions.
    }
}
