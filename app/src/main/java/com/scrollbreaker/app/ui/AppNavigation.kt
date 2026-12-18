package com.scrollbreaker.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.scrollbreaker.app.di.AppContainer
import com.scrollbreaker.app.ui.dashboard.DashboardScreen
import com.scrollbreaker.app.ui.setup.SetupScreen

private object Routes {
    const val DASHBOARD = "dashboard"
    const val SETUP = "setup"
}

@Composable
fun ScrollBreakerNavHost(container: AppContainer) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                container = container,
                onOpenSetup = { navController.navigate(Routes.SETUP) },
            )
        }
        composable(Routes.SETUP) {
            SetupScreen(
                container = container,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
