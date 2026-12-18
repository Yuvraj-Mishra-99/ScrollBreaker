package com.scrollbreaker.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scrollbreaker.app.core.PermissionSnapshot
import com.scrollbreaker.app.core.formatClock
import com.scrollbreaker.app.core.formatDuration
import com.scrollbreaker.app.domain.model.DashboardData
import com.scrollbreaker.app.domain.model.IntentDaySummary
import com.scrollbreaker.app.domain.model.IntentReason
import com.scrollbreaker.app.domain.model.OpportunityCost
import com.scrollbreaker.app.ui.components.ProgressRing
import com.scrollbreaker.app.ui.theme.AcidGreen
import com.scrollbreaker.app.ui.theme.Bone
import com.scrollbreaker.app.ui.theme.Ember
import com.scrollbreaker.app.ui.theme.Ink
import com.scrollbreaker.app.ui.theme.Sage
import com.scrollbreaker.app.ui.theme.SoftSky
import com.scrollbreaker.app.ui.theme.WarmAmber

/**
 * The top card: monitoring switch plus a five-segment permission meter.
 * Turning monitoring off stops the foreground service; permissions are managed in
 * the setup screen.
 */
@Composable
fun ServiceStatusCard(
    monitoringEnabled: Boolean,
    onMonitoringChange: (Boolean) -> Unit,
    permissions: PermissionSnapshot,
    onOpenSetup: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            (if (monitoringEnabled) AcidGreen else Sage).copy(alpha = 0.13f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (monitoringEnabled) AcidGreen else Sage,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Protection",
                        style = MaterialTheme.typography.titleMedium,
                        color = Bone,
                    )
                    Text(
                        text = if (monitoringEnabled) "Monitoring is on" else "Monitoring is paused",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (monitoringEnabled) AcidGreen else Sage,
                    )
                }
                Switch(
                    checked = monitoringEnabled,
                    onCheckedChange = onMonitoringChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Ink,
                        checkedTrackColor = AcidGreen,
                        uncheckedThumbColor = Sage,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.08f),
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(permissions.totalCount) { index ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (index < permissions.grantedCount) {
                                    AcidGreen
                                } else {
                                    Color.White.copy(alpha = 0.08f)
                                },
                            ),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${permissions.grantedCount} of ${permissions.totalCount} access checks",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sage,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenSetup) {
                    Text(
                        text = if (permissions.enforcementReady) "Review setup" else "Finish setup",
                        color = AcidGreen,
                    )
                }
            }
        }
    }
}

/**
 * One card that swaps between the live continuous-session timer and the active
 * cooldown countdown. The ring is a depleting timer during a lock and a filling
 * timer during normal use.
 */
@Composable
fun SessionCard(data: DashboardData) {
    val lock = data.activeLock
    val locked = lock != null
    val remaining = lock?.remainingMillis(data.nowElapsedMillis) ?: 0L
    val total = lock?.totalMillis() ?: 1L
    val progress = if (locked) {
        remaining.toFloat() / total.toFloat()
    } else {
        data.sessionMillis.toFloat() / data.sessionLimitMillis.toFloat()
    }.coerceIn(0f, 1f)

    val ringColor = when {
        locked -> WarmAmber
        progress >= 1f -> Ember
        progress >= 0.8f -> WarmAmber
        else -> AcidGreen
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (locked) "COOLDOWN ACTIVE" else "CONTINUOUS SESSION",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                        color = Sage,
                    )
                    Text(
                        text = if (locked) "Instagram is locked" else "Time on Instagram",
                        style = MaterialTheme.typography.titleMedium,
                        color = Bone,
                    )
                }
                if (locked) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(WarmAmber.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "LOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            ProgressRing(
                progress = progress,
                color = ringColor,
                diameter = 232.dp,
                strokeWidth = 16.dp,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (locked) "LEFT" else "SESSION",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                        color = Sage,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formatClock(
                            if (locked) remaining else data.sessionMillis,
                        ),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 40.sp,
                        ),
                        color = if (locked) WarmAmber else Bone,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (locked) {
                            "of ${formatClock(total)}"
                        } else {
                            "/ ${formatClock(data.sessionLimitMillis)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Sage,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = if (locked) {
                    "Unlocks automatically at 0:00."
                } else {
                    "Exit Instagram for 3 minutes to reset this sitting."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Sage,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Today's "Why did I open Instagram?" answers plus the toggle that enables the prompt.
 * Logged locally in Room; nothing leaves the device.
 */
@Composable
fun IntentBreakdownCard(
    summary: IntentDaySummary,
    promptEnabled: Boolean,
    onPromptChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(AcidGreen.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = AcidGreen,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ask Why I Opened Instagram",
                        style = MaterialTheme.typography.titleSmall,
                        color = Bone,
                    )
                    Text(
                        text = if (promptEnabled) {
                            "Quick prompt when a new session starts"
                        } else {
                            "Prompt is off"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Sage,
                    )
                }
                Switch(
                    checked = promptEnabled,
                    onCheckedChange = onPromptChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Ink,
                        checkedTrackColor = AcidGreen,
                        uncheckedThumbColor = Sage,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.08f),
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "TODAY'S INTENT BREAKDOWN",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                color = Sage,
            )
            Spacer(Modifier.height(8.dp))

            if (summary.total == 0) {
                Text(
                    text = "No intent logged yet today.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sage,
                )
            } else {
                Text(
                    text = "Opened ${summary.total} times today",
                    style = MaterialTheme.typography.titleSmall,
                    color = Bone,
                )
                Spacer(Modifier.height(6.dp))
                summary.ranked().forEach { (reason, count) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(intentColor(reason)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = reason.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = Bone,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${count}×",
                            style = MaterialTheme.typography.labelLarge,
                            color = AcidGreen,
                        )
                    }
                }
            }
        }
    }
}

private fun intentColor(reason: IntentReason): Color = when (reason) {
    IntentReason.CHECK_DM -> SoftSky
    IntentReason.POST_SOMETHING -> WarmAmber
    IntentReason.JUST_BORED -> Ember
}

@Composable
fun StatTile(    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = Bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Sage,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun OpportunityCostCard(cost: OpportunityCost, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AcidGreen.copy(alpha = 0.07f)),
        border = BorderStroke(1.dp, AcidGreen.copy(alpha = 0.20f)),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Insights,
                    contentDescription = null,
                    tint = AcidGreen,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "THE RECEIPTS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = AcidGreen,
                )
            }
            Spacer(Modifier.height(14.dp))

            if (cost.minutes == 0) {
                Text(
                    text = "Nothing to price yet.",
                    style = MaterialTheme.typography.titleMedium,
                    color = Bone,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Keep Instagram at zero and this card stays boring.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sage,
                )
            } else {
                Text(
                    text = "Instagram charged you ${formatDuration(cost.minutes * 60L)} today.",
                    style = MaterialTheme.typography.titleMedium,
                    color = Bone,
                )
                Spacer(Modifier.height(14.dp))
                CostRow(
                    icon = Icons.Rounded.MenuBook,
                    value = "${cost.bookPages} book pages",
                    detail = "at 2.5 minutes per page",
                )
                CostRow(
                    icon = Icons.Rounded.Movie,
                    value = "${cost.reels} Reels",
                    detail = "at 12 seconds each",
                )
                CostRow(
                    icon = Icons.Rounded.Timer,
                    value = "${cost.focusBlocks} focus blocks",
                    detail = "at 25 minutes each",
                )
            }
        }
    }
}

@Composable
private fun CostRow(icon: ImageVector, value: String, detail: String) {
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = AcidGreen, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(text = value, style = MaterialTheme.typography.titleSmall, color = Bone)
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = Sage)
        }
    }
}
