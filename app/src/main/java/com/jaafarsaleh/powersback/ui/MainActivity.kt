package com.jaafarsaleh.powersback.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.core.PowerSwitch
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.net.Server
import com.jaafarsaleh.powersback.service.PowerMonitorService
import com.jaafarsaleh.powersback.ui.theme.PowersBackTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TURN_ON = "turn_on"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        handleIntent(intent)
        PowerSwitch.ensureRunning(this)
        Server.sync()

        setContent {
            PowersBackTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }

    // The countdown warning stops as soon as the user touches the screen or leaves the app.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) PowerMonitorService.silenceWarning(this)
        return super.dispatchTouchEvent(ev)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) PowerMonitorService.silenceWarning(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_TURN_ON, false) == true && !Prefs.switchOn.value) {
            intent.removeExtra(EXTRA_TURN_ON)
            PowerSwitch.turnOn(this)
        }
    }
}

private enum class Screen { MAIN, SETTINGS, LOG, SETUP }

@Composable
private fun AppRoot() {
    var screen by rememberSaveable { mutableStateOf(if (Prefs.setupDone) Screen.MAIN else Screen.SETUP) }
    BackHandler(enabled = screen != Screen.MAIN && Prefs.setupDone) { screen = Screen.MAIN }
    when (screen) {
        Screen.MAIN -> MainScreen(
            onOpenSettings = { screen = Screen.SETTINGS },
            onOpenLog = { screen = Screen.LOG },
        )
        Screen.SETTINGS -> SettingsScreen(
            onBack = { screen = Screen.MAIN },
            onOpenSetup = { screen = Screen.SETUP },
        )
        Screen.LOG -> LogScreen(onBack = { screen = Screen.MAIN })
        Screen.SETUP -> SetupScreen(onDone = {
            Prefs.setupDone = true
            screen = Screen.MAIN
        })
    }
}
