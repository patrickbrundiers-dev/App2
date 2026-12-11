package de.vera.app

import android.app.Application

class VeraApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        de.vera.app.crash.CrashLog.install(this)
        container = AppContainer(this)
    }
}
