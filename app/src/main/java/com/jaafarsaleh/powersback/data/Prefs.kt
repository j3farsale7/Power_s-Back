package com.jaafarsaleh.powersback.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

enum class SoundMode { VOICE, VIDEO_RING, RINGTONE, CUSTOM }

/** Number of cycles meaning "keep going forever". */
const val INFINITE_CYCLES = -1

/** Everything the user can edit on the settings page. */
data class Settings(
    val confirmDelaySec: Int = 120,
    val cycles: Int = 1,
    val broadcast: Boolean = false,
    val skipCountdownSec: Int = 30,
    val soundMode: SoundMode = SoundMode.VOICE,
    val language: String = "ar",
    val voiceLanguage: String = "ar",
    val ringtoneUri: String? = null,
    val ringtoneName: String? = null,
    val customSoundUri: String? = null,
    val customSoundName: String? = null,
    val snoozeMin: Int = 5,
    val maxRingMin: Int = 10,
    val vibrate: Boolean = true,
    val shareData: Boolean = false,
    val city: String? = null,
)

/**
 * Small SharedPreferences wrapper. Holds the user settings (as a StateFlow so the UI
 * and service react to changes) plus the bits of runtime state that must survive a
 * process death or reboot.
 */
object Prefs {
    private lateinit var sp: SharedPreferences

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> get() = _settings

    private val _switchOn = MutableStateFlow(false)
    val switchOn: StateFlow<Boolean> get() = _switchOn

    fun init(context: Context) {
        sp = context.getSharedPreferences("powersback", Context.MODE_PRIVATE)
        // First run with the language setting: move older installs to the Arabic defaults.
        if (!sp.contains(K_LANGUAGE)) {
            sp.edit().remove("voice_lang").putString(K_LANGUAGE, Settings().language).apply()
        }
        _settings.value = readSettings()
        _switchOn.value = sp.getBoolean(K_SWITCH, false)
    }

    fun update(transform: (Settings) -> Settings) {
        val next = transform(_settings.value)
        writeSettings(next)
        _settings.value = next
    }

    fun setSwitchOn(on: Boolean) {
        sp.edit().putBoolean(K_SWITCH, on).apply()
        _switchOn.value = on
    }

    // ---- Runtime state ----
    var cyclesLeft: Int
        get() = sp.getInt("cycles_left", 1)
        set(v) = sp.edit().putInt("cycles_left", v).apply()

    var savedStage: String?
        get() = sp.getString("stage", null)
        set(v) = sp.edit().putString("stage", v).apply()

    /** When the current outage started, or 0 when no outage is being timed. */
    var outageStart: Long
        get() = sp.getLong("outage_start", 0L)
        set(v) = sp.edit().putLong("outage_start", v).apply()

    var lastConfirmedAt: Long
        get() = sp.getLong("last_confirmed", 0L)
        set(v) = sp.edit().putLong("last_confirmed", v).apply()

    var setupDone: Boolean
        get() = sp.getBoolean("setup_done", false)
        set(v) = sp.edit().putBoolean("setup_done", v).apply()

    var socketTipHidden: Boolean
        get() = sp.getBoolean("socket_tip_hidden", false)
        set(v) = sp.edit().putBoolean("socket_tip_hidden", v).apply()

    // ---- Server state ----
    var configUrl: String?
        get() = sp.getString("config_url", null)
        set(v) = sp.edit().putString("config_url", v).apply()

    var cachedConfig: String?
        get() = sp.getString("cached_config", null)
        set(v) = sp.edit().putString("cached_config", v).apply()

    /**
     * Random id used only to ignore our own UDP packets on the home Wi-Fi.
     * It never leaves the local network and is never sent to the server.
     */
    val lanSenderId: String
        get() = sp.getString("lan_sender_id", null) ?: UUID.randomUUID().toString().also {
            sp.edit().putString("lan_sender_id", it).apply()
        }

    private fun readSettings(): Settings {
        val d = Settings()
        return Settings(
            confirmDelaySec = sp.getInt("confirm_delay", d.confirmDelaySec),
            cycles = sp.getInt("cycles", d.cycles),
            broadcast = sp.getBoolean("broadcast", d.broadcast),
            skipCountdownSec = sp.getInt("skip_countdown", d.skipCountdownSec),
            soundMode = runCatching { SoundMode.valueOf(sp.getString("sound_mode", null)!!) }
                .getOrDefault(d.soundMode),
            language = sp.getString(K_LANGUAGE, d.language) ?: d.language,
            voiceLanguage = sp.getString("voice_lang", d.voiceLanguage) ?: d.voiceLanguage,
            ringtoneUri = sp.getString("ringtone_uri", null),
            ringtoneName = sp.getString("ringtone_name", null),
            customSoundUri = sp.getString("custom_uri", null),
            customSoundName = sp.getString("custom_name", null),
            snoozeMin = sp.getInt("snooze_min", d.snoozeMin),
            maxRingMin = sp.getInt("max_ring_min", d.maxRingMin),
            vibrate = sp.getBoolean("vibrate", d.vibrate),
            shareData = sp.getBoolean("share_data", d.shareData),
            city = sp.getString("city", null),
        )
    }

    private fun writeSettings(s: Settings) {
        sp.edit()
            .putInt("confirm_delay", s.confirmDelaySec)
            .putInt("cycles", s.cycles)
            .putBoolean("broadcast", s.broadcast)
            .putInt("skip_countdown", s.skipCountdownSec)
            .putString("sound_mode", s.soundMode.name)
            .putString(K_LANGUAGE, s.language)
            .putString("voice_lang", s.voiceLanguage)
            .putString("ringtone_uri", s.ringtoneUri)
            .putString("ringtone_name", s.ringtoneName)
            .putString("custom_uri", s.customSoundUri)
            .putString("custom_name", s.customSoundName)
            .putInt("snooze_min", s.snoozeMin)
            .putInt("max_ring_min", s.maxRingMin)
            .putBoolean("vibrate", s.vibrate)
            .putBoolean("share_data", s.shareData)
            .putString("city", s.city)
            .apply()
    }

    private const val K_SWITCH = "switch_on"
    private const val K_LANGUAGE = "app_lang"
}
