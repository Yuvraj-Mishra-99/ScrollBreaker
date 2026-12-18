package com.scrollbreaker.app

import android.app.Application
import com.scrollbreaker.app.di.AppContainer

class ScrollBreakerApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
