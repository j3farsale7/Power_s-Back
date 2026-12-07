package com.jaafarsaleh.powersback.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaafarsaleh.powersback.data.Prefs

/**
 * Restarts monitoring after a reboot or app update, but only if the switch was on.
 * If the phone died mid-outage, the service resumes timing it and confirms power
 * as soon as charging is detected.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (Prefs.switchOn.value) {
                    runCatching { PowerMonitorService.start(context, fresh = false) }
                }
            }
        }
    }
}
