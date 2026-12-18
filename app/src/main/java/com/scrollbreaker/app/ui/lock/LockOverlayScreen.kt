package com.scrollbreaker.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scrollbreaker.app.core.formatClock
import com.scrollbreaker.app.ui.components.ProgressRing
import com.scrollbreaker.app.ui.theme.AcidGreen
import com.scrollbreaker.app.ui.theme.Bone
import com.scrollbreaker.app.ui.theme.Sage
import com.scrollbreaker.app.ui.theme.WarmAmber

/**
 * Full-screen lock UI hosted by [com.scrollbreaker.app.service.LockOverlayService].
 * Back is deliberately swallowed: Home is allowed, dismissing the lock while
 * Instagram is visible is not.
 */
@Composable
fun LockOverlayScreen(state: LockUiState) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF07120B), Color(0xFF0C1B10), Color(0xFF07120B)),
                ),
            )
            .onKeyEvent { event -> event.key == Key.Back }
            .focusRequester(focusRequester)
            .focusable()
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Eco, null, tint = AcidGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "SCROLLBREAKER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = AcidGreen,
                )
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.Lock, null, tint = AcidGreen, modifier = Modifier.size(18.dp))
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val progress = if (state.totalMillis <= 0L) {
                    0f
                } else {
                    state.remainingMillis.toFloat() / state.totalMillis.toFloat()
                }
                ProgressRing(
                    progress = progress,
                    color = WarmAmber,
                    diameter = 260.dp,
                    strokeWidth = 14.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "COOLDOWN",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                            color = Sage,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = formatClock(state.remainingMillis),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 52.sp,
                            ),
                            color = Bone,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "until unlock",
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmAmber,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Instagram is on ice",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Bone,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "The lock lifts automatically at 0:00. No tasks, no passes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Sage,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                NudgeCard(state.nudge)
            }

            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun NudgeCard(nudge: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.04f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
    ) {
        Text(
            text = "\u201C$nudge\u201D",
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Sage,
            textAlign = TextAlign.Center,
        )
    }
}
