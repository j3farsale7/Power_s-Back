package com.jaafarsaleh.powersback.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.ui.theme.LampAmber

/** First-launch guide. Also reachable later from Settings. */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    // Re-check permission states whenever the user comes back from system settings.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val notifOk = remember(refresh) { DeviceSettings.hasNotificationPermission(ctx) }
    val batteryOk = remember(refresh) { DeviceSettings.isIgnoringBatteryOptimizations(ctx) }
    val fullScreenOk = remember(refresh) { DeviceSettings.canUseFullScreenIntent(ctx) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh++
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.setup_title), onBack = null) }) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card { LanguageRow() }

            Text(stringResource(R.string.setup_intro), style = MaterialTheme.typography.bodyLarge)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                StepCard(
                    title = stringResource(R.string.setup_notif_title),
                    body = stringResource(R.string.setup_notif_body),
                    done = notifOk,
                    action = stringResource(R.string.setup_allow),
                ) { notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }

            StepCard(
                title = stringResource(R.string.setup_battery_title),
                body = stringResource(R.string.setup_battery_body),
                done = batteryOk,
                action = stringResource(R.string.setup_allow),
            ) { DeviceSettings.requestBatteryExemption(ctx) }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                StepCard(
                    title = stringResource(R.string.setup_fullscreen_title),
                    body = stringResource(R.string.setup_fullscreen_body),
                    done = fullScreenOk,
                    action = stringResource(R.string.setup_open_settings),
                ) { DeviceSettings.openFullScreenIntentSettings(ctx) }
            }

            StepCard(
                title = stringResource(R.string.setup_bg_title),
                body = stringResource(DeviceSettings.backgroundHint()),
                done = null,
                action = stringResource(R.string.setup_open_settings),
            ) { DeviceSettings.openBackgroundSettings(ctx) }

            Card {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text(
                        stringResource(R.string.setup_data_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.setup_data_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    SwitchRow(
                        title = stringResource(R.string.setting_share_data),
                        subtitle = null,
                        checked = settings.shareData,
                        onChange = { on -> Prefs.update { it.copy(shareData = on) } },
                    )
                    if (settings.shareData) CityRow(settings.city)
                }
            }

            Card {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        stringResource(R.string.socket_tip_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.socket_tip_text), style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.setup_done))
            }
        }
    }
}

@Composable
private fun StepCard(title: String, body: String, done: Boolean?, action: String, onAction: () -> Unit) {
    Card {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (done == true) {
                    Text(stringResource(R.string.setup_done_mark), color = LampAmber, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
            if (done != true) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onAction) { Text(action) }
            }
        }
    }
}
