package com.scrollbreaker.app.ui.dashboard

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.scrollbreaker.app.core.formatDuration
import com.scrollbreaker.app.di.AppContainer
import com.scrollbreaker.app.domain.model.DashboardData
import com.scrollbreaker.app.ui.theme.AcidGreen
import com.scrollbreaker.app.ui.theme.Bone
import com.scrollbreaker.app.ui.theme.Sage
import com.scrollbreaker.app.ui.theme.SoftSky
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(container: AppContainer, onOpenSetup: () -> Unit) {
    val viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.factory(container))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Re-entering the dashboard after granting permissions in the setup screen does not
    // fire Activity ON_RESUME, so refresh once on composition as well.
    LaunchedEffect(Unit) { viewModel.refreshPermissions() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DashboardContent(
        state = state,
        onOpenSetup = onOpenSetup,
        onMonitoringChange = viewModel::setMonitoringEnabled,
        onIntentPromptChange = viewModel::setIntentPromptEnabled,
    )
}

@Composable
private fun DashboardContent(
    state: DashboardUiState,
    onOpenSetup: () -> Unit,
    onMonitoringChange: (Boolean) -> Unit,
    onIntentPromptChange: (Boolean) -> Unit,
) {
    val data = state.data
    val today = data.today

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { DashboardHeader(data = data, onOpenSetup = onOpenSetup) }

        item {
            ServiceStatusCard(
                monitoringEnabled = data.settings.monitoringEnabled,
                onMonitoringChange = onMonitoringChange,
                permissions = state.permissions,
                onOpenSetup = onOpenSetup,
            )
        }

        item { SessionCard(data = data) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatTile(
                    icon = Icons.Rounded.Timer,
                    value = formatDuration(today.instagramSeconds),
                    label = "today",
                    accent = AcidGreen,
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    icon = Icons.Rounded.TouchApp,
                    value = today.pickups.toString(),
                    label = "pickups",
                    accent = SoftSky,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            IntentBreakdownCard(
                summary = data.intentSummary,
                promptEnabled = data.settings.intentPromptEnabled,
                onPromptChange = onIntentPromptChange,
            )
        }

        item { OpportunityCostCard(cost = data.opportunityCost) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun DashboardHeader(data: DashboardData, onOpenSetup: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(AcidGreen.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Eco, contentDescription = null, tint = AcidGreen)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "ScrollBreaker",
                style = MaterialTheme.typography.titleLarge,
                color = Bone,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = data.today.date.format(
                    DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Sage,
            )
        }
        IconButton(onClick = onOpenSetup) {
            Icon(Icons.Rounded.Settings, contentDescription = "Protection setup", tint = Sage)
        }
    }
}
