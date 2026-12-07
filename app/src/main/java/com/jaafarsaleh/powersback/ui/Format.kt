package com.jaafarsaleh.powersback.ui

import android.content.res.Resources
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.data.INFINITE_CYCLES
import java.util.Locale

/** "Instant", "30 seconds", "2 minutes". */
fun Resources.delayLabel(sec: Int): String = when {
    sec <= 0 -> getString(R.string.delay_instant)
    sec % 60 == 0 -> getQuantityString(R.plurals.minutes, sec / 60, sec / 60)
    else -> getQuantityString(R.plurals.seconds, sec, sec)
}

/** Compact form for the status light: "0", "30s", "2m". */
fun Resources.delayShort(sec: Int): String = when {
    sec <= 0 -> AppLanguage.number(0)
    sec % 60 == 0 -> getString(R.string.short_minutes, sec / 60)
    else -> getString(R.string.short_seconds, sec)
}

fun Resources.cyclesLabel(cycles: Int): String =
    if (cycles == INFINITE_CYCLES) getString(R.string.cycles_infinite) else AppLanguage.number(cycles)

/** Each language is always shown in its own name. */
fun Resources.languageName(code: String): String =
    getString(if (code == AppLanguage.ARABIC) R.string.lang_arabic else R.string.lang_english)

fun Resources.minutesLabel(min: Int): String = getQuantityString(R.plurals.minutes, min, min)

/** "3h 52m", "12m", "40s". */
fun Resources.durationLabel(ms: Long): String {
    val totalMin = ms / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 -> getString(R.string.duration_hm, h, m)
        totalMin > 0 -> getString(R.string.duration_m, m)
        else -> getString(R.string.duration_s, ms / 1000)
    }
}

/** "1:05" countdown. */
fun clock(ms: Long): String {
    val s = (ms.coerceAtLeast(0) + 999) / 1000
    return String.format(Locale.getDefault(), "%d:%02d", s / 60, s % 60)
}
