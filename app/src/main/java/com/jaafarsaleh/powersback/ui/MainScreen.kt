package com.jaafarsaleh.powersback.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.core.Monitor
import com.jaafarsaleh.powersback.core.PowerSwitch
import com.jaafarsaleh.powersback.core.Stage
import com.jaafarsaleh.powersback.core.batteryInfo
import com.jaafarsaleh.powersback.data.INFINITE_CYCLES
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.service.AlarmPlayer
import com.jaafarsaleh.powersback.service.PowerMonitorService
import com.jaafarsaleh.powersback.ui.theme.LampRed
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

private const val LOW_BATTERY_PERCENT = 20

private data class ActivationTip(val showSocketTip: Boolean, val lowBatteryPercent: Int?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(onOpenSettings: () -> Unit, onOpenLog: () -> Unit) {
    val ctx = LocalContext.current
    val res = LocalResources.current
    val status by Monitor.status.collectAsStateWithLifecycle()
    val settings by Prefs.settings.collectAsStateWithLifecycle()
    val on by Prefs.switchOn.collectAsStateWithLifecycle()
    var tip by remember { mutableStateOf<ActivationTip?>(null) }
    val switchPlayer = remember { AlarmPlayer(ctx) }
    DisposableEffect(Unit) { onDispose { switchPlayer.stop() } }

    fun activate() {
        if (!PowerSwitch.turnOn(ctx)) {
            Toast.makeText(ctx, R.string.toast_could_not_start, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(ctx, R.string.status_activated, Toast.LENGTH_SHORT).show()
        val battery = ctx.batteryInfo()
        val low = if (!battery.pluggedIn && battery.percent <= LOW_BATTERY_PERCENT) battery.percent else null
        if (!Prefs.socketTipHidden || low != null) tip = ActivationTip(!Prefs.socketTipHidden, low)
        switchPlayer.playSwitch(settings.voiceLanguage, on = true)
    }

    // Notifications are essential (status + alarm), so ask right before the first activation.
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        activate()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings_title))
                    }
                },
                actions = {
                    IconButton(onClick = onOpenLog) {
                        Icon(painterResource(R.drawable.ic_history), stringResource(R.string.log_title))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Spacer(Modifier.height(16.dp))
            RetroPowerButton(
                on = on,
                label = stringResource(R.string.main_switch),
                stateLabel = stringResource(if (on) R.string.switch_state_on else R.string.switch_state_off),
                onClick = {
                    if (on) {
                        PowerSwitch.turnOff(ctx)
                        switchPlayer.playSwitch(settings.voiceLanguage, on = false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !DeviceSettings.hasNotificationPermission(ctx)
                    ) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        activate()
                    }
                },
            )
            Spacer(Modifier.height(20.dp))
            // Fixed room for the status text and buttons, so changing state never moves the lights.
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 172.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                StatusPanel(on, status.stage, status.deadline, status.outageStart, settings.snoozeMin > 0)
            }
            Spacer(Modifier.height(28.dp))

            val cyclesValue = if (on) status.cyclesLeft else settings.cycles
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatusLight(
                    active = on,
                    text = res.delayShort(settings.confirmDelaySec),
                    caption = stringResource(R.string.light_delay),
                    description = stringResource(R.string.light_delay_desc, res.delayLabel(settings.confirmDelaySec)),
                )
                StatusLight(
                    active = on,
                    text = if (cyclesValue == INFINITE_CYCLES) stringResource(R.string.infinity) else AppLanguage.number(cyclesValue),
                    caption = stringResource(R.string.light_cycles),
                    description = stringResource(R.string.light_cycles_desc, res.cyclesLabel(cyclesValue)),
                )
                StatusLight(
                    active = on && settings.broadcast,
                    icon = painterResource(R.drawable.ic_wifi),
                    caption = stringResource(R.string.light_broadcast),
                    description = stringResource(
                        if (settings.broadcast) R.string.light_broadcast_on else R.string.light_broadcast_off
                    ),
                )
                StatusLight(
                    active = on && settings.snoozeMin > 0,
                    icon = painterResource(R.drawable.ic_snooze),
                    caption = stringResource(R.string.light_snooze),
                    description = if (settings.snoozeMin > 0)
                        stringResource(R.string.light_snooze_on, res.minutesLabel(settings.snoozeMin))
                    else stringResource(R.string.light_snooze_off),
                )
                StatusLight(
                    active = on && settings.shareData,
                    icon = painterResource(R.drawable.ic_cloud),
                    caption = stringResource(R.string.light_sharing),
                    description = stringResource(
                        if (settings.shareData) R.string.light_sharing_on else R.string.light_sharing_off
                    ),
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    tip?.let { t ->
        ActivationTipDialog(t) { hideSocketTip ->
            if (hideSocketTip) Prefs.socketTipHidden = true
            tip = null
        }
    }
}

@Composable
private fun StatusPanel(on: Boolean, stage: Stage, deadline: Long, outageStart: Long, snoozeEnabled: Boolean) {
    val ctx = LocalContext.current
    val res = LocalResources.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(stage, deadline) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    val shownStage = if (on) stage.takeIf { it != Stage.OFF } ?: Stage.ACTIVATED else Stage.OFF
    Text(
        stringResource(shownStage.label),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        color = if (shownStage == Stage.RINGING || shownStage == Stage.COUNTDOWN) LampRed
        else MaterialTheme.colorScheme.onBackground,
    )
    val detail: String? = when {
        !on -> stringResource(R.string.status_off_hint)
        stage == Stage.CONFIRMING || stage == Stage.COUNTDOWN || stage == Stage.SNOOZED ->
            if (deadline > 0) clock(deadline - now) else null
        stage == Stage.ARMED && outageStart > 0 -> stringResource(
            R.string.outage_running,
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(outageStart)),
            res.durationLabel(now - outageStart),
        )
        else -> null
    }
    if (detail != null) {
        Spacer(Modifier.height(6.dp))
        Text(
            detail,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    // Inline controls while something is happening.
    when (stage) {
        Stage.COUNTDOWN -> ActionRow {
            Button(onClick = { PowerMonitorService.send(ctx, PowerMonitorService.ACTION_SKIP) }) {
                Text(stringResource(R.string.action_skip))
            }
        }
        Stage.RINGING -> ActionRow {
            Button(
                onClick = { PowerMonitorService.send(ctx, PowerMonitorService.ACTION_STOP_ALARM) },
                colors = ButtonDefaults.buttonColors(containerColor = LampRed),
            ) { Text(stringResource(R.string.action_stop)) }
            if (snoozeEnabled) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = { PowerMonitorService.send(ctx, PowerMonitorService.ACTION_SNOOZE) }) {
                    Text(stringResource(R.string.action_snooze))
                }
            }
        }
        Stage.SNOOZED -> ActionRow {
            OutlinedButton(onClick = { PowerMonitorService.send(ctx, PowerMonitorService.ACTION_STOP_ALARM) }) {
                Text(stringResource(R.string.action_stop))
            }
        }
        else -> Unit
    }
}

@Composable
private fun ActionRow(content: @Composable () -> Unit) {
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) { content() }
}

@Composable
private fun ActivationTipDialog(tip: ActivationTip, onDismiss: (hideSocketTip: Boolean) -> Unit) {
    var dontShow by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { onDismiss(dontShow) },
        title = {
            Text(
                stringResource(
                    if (tip.lowBatteryPercent != null) R.string.low_battery_title else R.string.socket_tip_title
                )
            )
        },
        text = {
            Column {
                if (tip.lowBatteryPercent != null) {
                    Text(stringResource(R.string.low_battery_text, tip.lowBatteryPercent))
                    if (tip.showSocketTip) Spacer(Modifier.height(12.dp))
                }
                if (tip.showSocketTip) {
                    Text(stringResource(R.string.socket_tip_text))
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = dontShow, onCheckedChange = { dontShow = it })
                        Text(stringResource(R.string.dont_show_again))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDismiss(dontShow) }) { Text(stringResource(R.string.got_it)) } },
    )
}
