package com.jaafarsaleh.powersback.core

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.service.Notifications
import java.util.Locale

/**
 * The app's own language setting. Arabic is the default whatever the phone's language is.
 * Services and notifications call [wrap] each time, so they follow a change immediately.
 */
object AppLanguage {
    const val ARABIC = "ar"
    const val ENGLISH = "en"
    val SUPPORTED = listOf(ARABIC, ENGLISH)

    private const val LAUNCHER_ARABIC = "com.jaafarsaleh.powersback.ui.LauncherArabic"
    private const val LAUNCHER_ENGLISH = "com.jaafarsaleh.powersback.ui.LauncherEnglish"

    /** ar-SY gives the Levantine month names used in Syria (شباط, آذار, ...). */
    private val arabicLocale: Locale = Locale.forLanguageTag("ar-SY")

    private fun locale(): Locale =
        if (Prefs.settings.value.language == ENGLISH) Locale.ENGLISH else arabicLocale

    /** Makes dates and number formatting follow the chosen language. */
    fun applyDefault() = Locale.setDefault(locale())

    fun wrap(base: Context): Context {
        applyDefault()
        val config = Configuration(base.resources.configuration).apply { setLocale(locale()) }
        return base.createConfigurationContext(config)
    }

    /** A number in the current language's digits. */
    fun number(value: Int): String = String.format(Locale.getDefault(), "%d", value)

    /**
     * Android draws the home screen name from the phone's language, so each app language
     * has its own launcher entry. Also asks the Quick Settings tile to redraw its name.
     */
    fun syncSystemName(context: Context) {
        val app = context.applicationContext
        val english = Prefs.settings.value.language == ENGLISH
        // Enable the new entry first so the app is never left without a launcher icon.
        setLauncherEntry(app, if (english) LAUNCHER_ENGLISH else LAUNCHER_ARABIC, enabled = true)
        setLauncherEntry(app, if (english) LAUNCHER_ARABIC else LAUNCHER_ENGLISH, enabled = false)
        PowerSwitch.refreshTile(app)
    }

    private fun setLauncherEntry(context: Context, className: String, enabled: Boolean) {
        val pm = context.packageManager
        val component = ComponentName(context.packageName, className)
        val current = pm.getComponentEnabledSetting(component)
        val isEnabled = if (current == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) {
            className == LAUNCHER_ARABIC
        } else {
            current == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        if (isEnabled == enabled) return
        pm.setComponentEnabledSetting(
            component,
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    /** Switches language and refreshes everything already on screen. */
    fun change(context: Context, code: String) {
        if (code == Prefs.settings.value.language) return
        Prefs.update { it.copy(language = code) }
        applyDefault()
        val app = context.applicationContext
        Notifications.createChannels(app)
        Notifications.refreshStatus(app)
        syncSystemName(app)
        (context as? Activity)?.recreate()
    }
}
