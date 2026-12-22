package com.example

import android.app.Application
import com.example.core.ensureFirebaseInitialized

class FiberApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ensureFirebaseInitialized(this)
    }
}
