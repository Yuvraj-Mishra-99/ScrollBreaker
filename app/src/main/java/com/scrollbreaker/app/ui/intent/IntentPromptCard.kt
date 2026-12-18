package com.scrollbreaker.app.ui.intent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scrollbreaker.app.domain.model.IntentReason
import com.scrollbreaker.app.ui.theme.AcidGreen
import com.scrollbreaker.app.ui.theme.Bone
import com.scrollbreaker.app.ui.theme.Sage

/**
 * Small, non-blocking card shown over Instagram at the start of a new sitting.
 * It never covers the whole screen and auto-dismisses.
 */
@Composable
fun IntentPromptCard(
    onReason: (IntentReason) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111A13)),
        border = BorderStroke(1.dp, AcidGreen.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Eco,
                    contentDescription = null,
                    tint = AcidGreen,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "WHY NOW?",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = AcidGreen,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = Sage,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = "Why are you opening Instagram?",
                style = MaterialTheme.typography.titleMedium,
                color = Bone,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = "Three seconds of honesty. The scroll can wait.",
                style = MaterialTheme.typography.bodySmall,
                color = Sage,
            )
            Spacer(Modifier.size(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IntentOption("Check a DM", Modifier.weight(1f)) { onReason(IntentReason.CHECK_DM) }
                IntentOption("Post something", Modifier.weight(1f)) { onReason(IntentReason.POST_SOMETHING) }
                IntentOption("Just bored", Modifier.weight(1f)) { onReason(IntentReason.JUST_BORED) }
            }
        }
    }
}

@Composable
private fun IntentOption(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, AcidGreen.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Bone,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}
