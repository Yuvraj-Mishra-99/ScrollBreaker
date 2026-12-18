package com.scrollbreaker.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.scrollbreaker.app.ui.ScrollBreakerNavHost
import com.scrollbreaker.app.ui.theme.ScrollBreakerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as ScrollBreakerApp).container
        setContent {
            ScrollBreakerTheme {
                ScrollBreakerNavHost(container)
            }
        }

        // Treat the whole activity as sensitive: obscured touches are dropped, and on
        // Android 14+ accessibility services that are not declared tools cannot read or
        // activate these controls (including the monitoring switch).
        window.decorView.filterTouchesWhenObscured = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            window.decorView.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
        }
    }

    override fun onResume() {
        super.onResume()
        // Returning from a settings screen (or a reboot) may be the moment protection
        // becomes possible again. The service is idempotent.
        val container = (application as ScrollBreakerApp).container
        lifecycleScope.launch {
            if (container.settingsRepository.current().monitoringEnabled &&
                container.permissionChecker.hasUsageAccess()
            ) {
                container.monitoringServiceManager.start()
            }
        }
    }
}
