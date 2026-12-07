package com.jaafarsaleh.powersback.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.service.quicksettings.TileService
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.service.PowerMonitorService
import com.jaafarsaleh.powersback.tile.PowerTileService

/** The one big switch. */
object PowerSwitch {

    /** Turns the switch on. Returns false if Android refused to start the service. */
    fun turnOn(context: Context): Boolean {
        Prefs.setSwitchOn(true)
        return try {
            PowerMonitorService.start(context, fresh = true)
            true
        } catch (e: Exception) {
            // e.g. ForegroundServiceStartNotAllowedException when started from the background.
            Prefs.setSwitchOn(false)
            false
        }
    }

    fun turnOff(context: Context) {
        Prefs.setSwitchOn(false)
        try {
            context.startService(
                Intent(context, PowerMonitorService::class.java)
                    .setAction(PowerMonitorService.ACTION_STOP)
            )
        } catch (_: Exception) {
            // Service not running and we're in the background: nothing to stop.
        }
        refreshTile(context)
    }

    /** Makes sure the service is alive if the switch is on (e.g. after the app was killed). */
    fun ensureRunning(context: Context) {
        if (Prefs.switchOn.value && Monitor.status.value.stage == Stage.OFF) {
            try {
                PowerMonitorService.start(context, fresh = false)
            } catch (_: Exception) {
            }
        }
    }

    fun refreshTile(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    context, ComponentName(context, PowerTileService::class.java)
                )
            }
        }
    }
}

data class BatteryInfo(val percent: Int, val pluggedIn: Boolean)

fun Context.batteryInfo(): BatteryInfo {
    val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val plugged = (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    val pct = if (level >= 0 && scale > 0) level * 100 / scale else 100
    return BatteryInfo(pct, plugged)
}
