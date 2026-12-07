package com.jaafarsaleh.powersback.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.core.Monitor
import com.jaafarsaleh.powersback.core.PowerSwitch
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.ui.MainActivity

/** Quick Settings tile that flips the main switch without opening the app. */
@RequiresApi(Build.VERSION_CODES.N)
class PowerTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        render()
    }

    override fun onClick() {
        super.onClick()
        if (Prefs.switchOn.value) {
            PowerSwitch.turnOff(this)
        } else if (!PowerSwitch.turnOn(this)) {
            // Android refused to start the service from here; open the app to do it.
            openAppAndTurnOn()
        }
        render()
    }

    private fun render() {
        val tile = qsTile ?: return
        val on = Prefs.switchOn.value
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        val localized = AppLanguage.wrap(this)
        tile.label = localized.getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (on) {
                localized.getString(Monitor.status.value.stage.label).substringBefore(',').substringBefore('،')
            } else {
                localized.getString(R.string.status_off)
            }
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openAppAndTurnOn() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MainActivity.EXTRA_TURN_ON, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
