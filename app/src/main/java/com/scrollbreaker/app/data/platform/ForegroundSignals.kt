package com.scrollbreaker.app.data.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground signal derived from UsageStats by the monitor. Accessibility is
 * intentionally scoped to Instagram, so it cannot tell us when the user leaves;
 * this monotonic-fed signal is the authoritative "is Instagram open" answer.
 */
class UsageForegroundSignal {
    private val _instagramForeground = MutableStateFlow(false)
    val instagramForeground: StateFlow<Boolean> = _instagramForeground.asStateFlow()

    fun update(isForeground: Boolean) {
        _instagramForeground.value = isForeground
    }
}
