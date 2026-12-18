package com.scrollbreaker.app.di

import android.content.Context
import com.scrollbreaker.app.core.PermissionChecker
import com.scrollbreaker.app.core.SystemTimeProvider
import com.scrollbreaker.app.core.TimeProvider
import com.scrollbreaker.app.data.local.ScrollBreakerDatabase
import com.scrollbreaker.app.data.local.sessionDataStore
import com.scrollbreaker.app.data.local.settingsDataStore
import com.scrollbreaker.app.data.platform.UsageForegroundSignal
import com.scrollbreaker.app.data.repository.LockRepositoryImpl
import com.scrollbreaker.app.data.repository.IntentRepositoryImpl
import com.scrollbreaker.app.data.repository.SessionStateRepositoryImpl
import com.scrollbreaker.app.data.repository.SettingsRepositoryImpl
import com.scrollbreaker.app.data.repository.StatsRepositoryImpl
import com.scrollbreaker.app.domain.repository.LockRepository
import com.scrollbreaker.app.domain.repository.IntentRepository
import com.scrollbreaker.app.domain.repository.SessionStateRepository
import com.scrollbreaker.app.domain.repository.SettingsRepository
import com.scrollbreaker.app.domain.repository.StatsRepository
import com.scrollbreaker.app.domain.usecase.ComputeOpportunityCostUseCase
import com.scrollbreaker.app.domain.usecase.ObserveDashboardUseCase
import com.scrollbreaker.app.domain.usecase.ReconcileLockUseCase
import com.scrollbreaker.app.domain.usecase.RestoreLockAfterBootUseCase
import com.scrollbreaker.app.domain.usecase.TrackInstagramSessionUseCase
import com.scrollbreaker.app.service.InstagramAccessibilityService
import com.scrollbreaker.app.service.MonitoringServiceManager
import com.scrollbreaker.app.service.NotificationHelper
import com.scrollbreaker.app.widget.ScrollBreakerWidgetUpdater

/**
 * Manual dependency injection. One graph per process, created by
 * [com.scrollbreaker.app.ScrollBreakerApp]. Keeping it explicit makes the
 * architecture readable and avoids annotation-processor overhead for an app this size.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val timeProvider: TimeProvider = SystemTimeProvider(appContext)

    private val database = ScrollBreakerDatabase.get(appContext)

    val settingsRepository: SettingsRepository =
        SettingsRepositoryImpl(appContext.settingsDataStore)

    val sessionStateRepository: SessionStateRepository =
        SessionStateRepositoryImpl(appContext.sessionDataStore)

    val statsRepository: StatsRepository =
        StatsRepositoryImpl(database.usageDayDao(), timeProvider)

    val lockRepository: LockRepository = LockRepositoryImpl(database, timeProvider)

    val intentRepository: IntentRepository =
        IntentRepositoryImpl(database.intentEventDao(), timeProvider)

    val permissionChecker = PermissionChecker(
        context = appContext,
        accessibilityServiceClass = InstagramAccessibilityService::class.java,
    )

    val widgetUpdater = ScrollBreakerWidgetUpdater(
        context = appContext,
        statsRepository = statsRepository,
        lockRepository = lockRepository,
        sessionStateRepository = sessionStateRepository,
        timeProvider = timeProvider,
    )

    val usageForegroundSignal = UsageForegroundSignal()
    val notificationHelper = NotificationHelper(appContext)
    val monitoringServiceManager = MonitoringServiceManager(appContext)

    val trackInstagramSessionUseCase = TrackInstagramSessionUseCase(
        sessionStateRepository = sessionStateRepository,
        lockRepository = lockRepository,
        timeProvider = timeProvider,
    )

    val reconcileLockUseCase = ReconcileLockUseCase(
        lockRepository = lockRepository,
        timeProvider = timeProvider,
    )

    val restoreLockAfterBootUseCase = RestoreLockAfterBootUseCase(
        lockRepository = lockRepository,
        timeProvider = timeProvider,
    )

    private val computeOpportunityCost = ComputeOpportunityCostUseCase()

    val observeDashboardUseCase = ObserveDashboardUseCase(
        statsRepository = statsRepository,
        settingsRepository = settingsRepository,
        lockRepository = lockRepository,
        sessionStateRepository = sessionStateRepository,
        intentRepository = intentRepository,
        timeProvider = timeProvider,
        computeOpportunityCost = computeOpportunityCost,
    )
}
