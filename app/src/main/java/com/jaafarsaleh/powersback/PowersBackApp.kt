package com.jaafarsaleh.powersback

import android.app.Application
import android.content.res.Configuration
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.data.OutageLog
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.data.UploadQueue
import com.jaafarsaleh.powersback.net.Server
import com.jaafarsaleh.powersback.service.Notifications

class PowersBackApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        AppLanguage.applyDefault()
        OutageLog.init(this)
        UploadQueue.init(this)
        Server.init()
        Notifications.createChannels(this)
        AppLanguage.syncSystemName(this)
    }

    /** Android resets the default locale when the phone's configuration changes. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.applyDefault()
    }
}
