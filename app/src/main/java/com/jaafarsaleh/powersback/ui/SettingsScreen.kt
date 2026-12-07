package com.jaafarsaleh.powersback.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.data.City
import com.jaafarsaleh.powersback.data.INFINITE_CYCLES
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.data.SoundMode
import com.jaafarsaleh.powersback.service.AlarmPlayer
import kotlinx.coroutines.delay

private val DELAY_OPTIONS = listOf(0, 15, 30, 60, 120, 180, 300, 600)
private val CYCLE_OPTIONS = listOf(1, 2, 3, 4, 5, INFINITE_CYCLES)
private val SKIP_OPTIONS = listOf(0, 10, 15, 30, 45, 60)
private val SNOOZE_OPTIONS = listOf(0, 5, 10, 15, 20, 30)
private val MAX_RING_OPTIONS = listOf(1, 2, 3, 5, 10) // AlarmPlayer.MAX_RING_MS caps it at 10

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenSetup: () -> Unit) {
    val ctx = LocalContext.current
    val res = LocalResources.current
    val s by Prefs.settings.collectAsStateWithLifecycle()

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = res.data?.let {
            IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } ?: return@rememberLauncherForActivityResult
        val name = runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull()
        Prefs.update { it.copy(soundMode = SoundMode.RINGTONE, ringtoneUri = uri.toString(), ringtoneName = name) }
    }

    // System file picker: no broad storage permission needed.
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val name = runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        Prefs.update { it.copy(soundMode = SoundMode.CUSTOM, customSoundUri = uri.toString(), customSoundName = name) }
    }

    val localNetPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) Prefs.update { it.copy(broadcast = true) }
    }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.settings_title), onBack) }) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            SectionHeader(stringResource(R.string.section_language))
            LanguageRow()

            HorizontalDivider(Modifier.padding(top = 16.dp))
            SectionHeader(stringResource(R.string.section_detection))
            ChoiceRow(
                title = stringResource(R.string.setting_delay),
                current = s.confirmDelaySec,
                options = DELAY_OPTIONS,
                label = { res.delayLabel(it) },
                onSelect = { v -> Prefs.update { it.copy(confirmDelaySec = v) } },
            )
            Text(
                stringResource(R.string.setting_delay_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            ChoiceRow(
                title = stringResource(R.string.setting_cycles),
                current = s.cycles,
                options = CYCLE_OPTIONS,
                label = { res.cyclesLabel(it) },
                onSelect = { v -> Prefs.update { it.copy(cycles = v) } },
            )
            ChoiceRow(
                title = stringResource(R.string.setting_skip),
                current = s.skipCountdownSec,
                options = SKIP_OPTIONS,
                label = {
                    if (it == 0) res.getString(R.string.skip_off)
                    else res.getQuantityString(R.plurals.seconds, it, it)
                },
                onSelect = { v -> Prefs.update { it.copy(skipCountdownSec = v) } },
            )

            HorizontalDivider(Modifier.padding(top = 16.dp))
            SectionHeader(stringResource(R.string.section_sharing))
            SwitchRow(
                title = stringResource(R.string.setting_broadcast),
                subtitle = stringResource(R.string.setting_broadcast_help),
                checked = s.broadcast,
                onChange = { on ->
                    if (on && DeviceSettings.needsLocalNetworkPermission(ctx)) {
                        localNetPermission.launch(DeviceSettings.LOCAL_NETWORK_PERMISSION)
                    } else {
                        Prefs.update { it.copy(broadcast = on) }
                    }
                },
            )
            SwitchRow(
                title = stringResource(R.string.setting_share_data),
                subtitle = stringResource(R.string.setting_share_data_help),
                checked = s.shareData,
                onChange = { on -> Prefs.update { it.copy(shareData = on) } },
            )
            CityRow(s.city)

            HorizontalDivider(Modifier.padding(top = 16.dp))
            SectionHeader(stringResource(R.string.section_alarm))
            RadioRow(
                title = stringResource(R.string.sound_voice),
                subtitle = stringResource(R.string.sound_voice_help),
                selected = s.soundMode == SoundMode.VOICE,
                onClick = { Prefs.update { it.copy(soundMode = SoundMode.VOICE) } },
            )
            RadioRow(
                title = stringResource(R.string.sound_video_ring),
                subtitle = stringResource(R.string.sound_video_ring_help),
                selected = s.soundMode == SoundMode.VIDEO_RING,
                onClick = { Prefs.update { it.copy(soundMode = SoundMode.VIDEO_RING) } },
            )
            RadioRow(
                title = stringResource(R.string.sound_ringtone),
                subtitle = s.ringtoneName ?: stringResource(R.string.sound_ringtone_help),
                selected = s.soundMode == SoundMode.RINGTONE,
                onClick = {
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, res.getString(R.string.sound_ringtone))
                    s.ringtoneUri?.let { intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, it.toUri()) }
                    runCatching { ringtonePicker.launch(intent) }
                },
            )
            RadioRow(
                title = stringResource(R.string.sound_custom),
                subtitle = s.customSoundName ?: stringResource(R.string.sound_custom_help),
                selected = s.soundMode == SoundMode.CUSTOM,
                onClick = { runCatching { filePicker.launch(arrayOf("audio/*")) } },
            )
            ChoiceRow(
                title = stringResource(R.string.setting_voice_language),
                current = s.voiceLanguage,
                options = AppLanguage.SUPPORTED,
                label = { res.languageName(it) },
                onSelect = { v -> Prefs.update { it.copy(voiceLanguage = v) } },
            )
            ChoiceRow(
                title = stringResource(R.string.setting_snooze),
                current = s.snoozeMin,
                options = SNOOZE_OPTIONS,
                label = { if (it == 0) res.getString(R.string.off) else res.minutesLabel(it) },
                onSelect = { v -> Prefs.update { it.copy(snoozeMin = v) } },
            )
            ChoiceRow(
                title = stringResource(R.string.setting_max_ring),
                current = s.maxRingMin,
                options = MAX_RING_OPTIONS,
                label = { res.minutesLabel(it) },
                onSelect = { v -> Prefs.update { it.copy(maxRingMin = v) } },
            )
            SwitchRow(
                title = stringResource(R.string.setting_vibrate),
                subtitle = null,
                checked = s.vibrate,
                onChange = { on -> Prefs.update { it.copy(vibrate = on) } },
            )
            PreviewButton()

            HorizontalDivider(Modifier.padding(top = 16.dp))
            SectionHeader(stringResource(R.string.section_about))
            ClickRow(stringResource(R.string.setting_setup_guide), stringResource(R.string.setting_setup_guide_help), onOpenSetup)
            ClickRow(
                stringResource(R.string.setting_background),
                stringResource(DeviceSettings.backgroundHint()),
                onClick = { DeviceSettings.openBackgroundSettings(ctx) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ClickRow(
                    stringResource(R.string.setting_notifications),
                    null,
                    onClick = { DeviceSettings.openNotificationSettings(ctx) },
                )
            }
        }
    }
}

/** Preferred app language. Also shown in the first-launch guide. */
@Composable
fun LanguageRow() {
    val ctx = LocalContext.current
    val res = LocalResources.current
    val s by Prefs.settings.collectAsStateWithLifecycle()
    ChoiceRow(
        title = stringResource(R.string.setting_app_language),
        current = s.language,
        options = AppLanguage.SUPPORTED,
        label = { res.languageName(it) },
        onSelect = { AppLanguage.change(ctx, it) },
    )
}

@Composable
fun CityRow(city: String?) {
    val res = LocalResources.current
    val options: List<City?> = listOf<City?>(null) + City.entries
    ChoiceRow(
        title = stringResource(R.string.setting_city),
        current = City.fromCode(city),
        options = options,
        label = { c -> c?.let { res.getString(it.label) } ?: res.getString(R.string.city_prefer_not) },
        onSelect = { c -> Prefs.update { it.copy(city = c?.code) } },
    )
}

/** Plays the chosen alarm sound for a few seconds. */
@Composable
private fun PreviewButton() {
    val ctx = LocalContext.current
    val player = remember { AlarmPlayer(ctx) }
    var playing by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    LaunchedEffect(playing) {
        if (playing) {
            player.start(Prefs.settings.value.copy(vibrate = false))
            delay(8_000)
            player.stop()
            playing = false
        } else {
            player.stop()
        }
    }
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        OutlinedButton(onClick = { playing = !playing }) {
            Text(stringResource(if (playing) R.string.preview_stop else R.string.preview_sound))
        }
    }
}
