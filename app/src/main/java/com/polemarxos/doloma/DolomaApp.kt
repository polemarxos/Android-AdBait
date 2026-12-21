package com.polemarxos.doloma

import android.app.Application
import com.polemarxos.doloma.data.DebugLog
import com.polemarxos.doloma.data.History
import com.polemarxos.doloma.data.Prefs

class DolomaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DebugLog.init(this)
        Prefs.init(this)
        History.init(this)
    }
}
