package com.kidstok

import android.app.Application
import com.kidstok.data.SessionLog

/**
 * Application entry point. Initialises the persistent session log; this is
 * also where a DI graph or WorkManager setup would live as the app grows.
 */
class KidStokApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionLog.init(this)
    }
}
