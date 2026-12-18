package com.scrollbreaker.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scrollbreaker.app.core.PermissionChecker
import com.scrollbreaker.app.core.PermissionSnapshot
import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.di.AppContainer
import com.scrollbreaker.app.domain.model.DashboardData
import com.scrollbreaker.app.domain.repository.SettingsRepository
import com.scrollbreaker.app.domain.usecase.ObserveDashboardUseCase
import com.scrollbreaker.app.service.MonitoringServiceManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val data: DashboardData,
    val permissions: PermissionSnapshot,
)

class DashboardViewModel(
    observeDashboard: ObserveDashboardUseCase,
    private val settingsRepository: SettingsRepository,
    private val monitoringServiceManager: MonitoringServiceManager,
    private val permissionChecker: PermissionChecker,
    timeProvider: TimeProvider,
) : ViewModel() {

    private val permissionSnapshot = MutableStateFlow(permissionChecker.snapshot())

    val uiState: StateFlow<DashboardUiState> = combine(
        observeDashboard(),
        permissionSnapshot,
    ) { data, permissions ->
        DashboardUiState(data = data, permissions = permissions)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(
            data = DashboardData.empty(timeProvider.today(), timeProvider.elapsedRealtime()),
            permissions = permissionSnapshot.value,
        ),
    )

    /** Called on ON_RESUME: permissions changed while the user was in Android Settings. */
    fun refreshPermissions() {
        permissionSnapshot.value = permissionChecker.snapshot()
    }

    fun setMonitoringEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.update { it.copy(monitoringEnabled = enabled) }
        if (enabled && permissionChecker.hasUsageAccess()) {
            monitoringServiceManager.start()
        } else {
            monitoringServiceManager.stop()
        }
    }

    fun setIntentPromptEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.update { it.copy(intentPromptEnabled = enabled) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                DashboardViewModel(
                    observeDashboard = container.observeDashboardUseCase,
                    settingsRepository = container.settingsRepository,
                    monitoringServiceManager = container.monitoringServiceManager,
                    permissionChecker = container.permissionChecker,
                    timeProvider = container.timeProvider,
                )
            }
        }
    }
}
