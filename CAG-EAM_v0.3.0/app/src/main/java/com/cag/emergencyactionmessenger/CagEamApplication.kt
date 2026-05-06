package com.cag.emergencyactionmessenger

import android.app.Application
import com.cag.emergencyactionmessenger.util.CrashLogger

class CagEamApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLogger.init(this)
    }
}
