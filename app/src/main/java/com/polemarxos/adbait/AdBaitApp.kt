package com.polemarxos.adbait

import android.app.Application
import com.polemarxos.adbait.data.DebugLog
import com.polemarxos.adbait.data.History
import com.polemarxos.adbait.data.Prefs

class AdBaitApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DebugLog.init(this)
        Prefs.init(this)
        History.init(this)
    }
}
