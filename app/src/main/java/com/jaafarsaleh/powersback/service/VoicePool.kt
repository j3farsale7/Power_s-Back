package com.jaafarsaleh.powersback.service

import android.content.Context

/**
 * Built-in voice clips live in `assets/voices/<lang>/<category>/`.
 * Drop any number of .mp3/.ogg/.m4a/.wav files in a folder and the app picks
 * one at random each time. See assets/voices/README.txt.
 */
object VoicePool {
    enum class Category(val dir: String) {
        POWER_BACK("power_back"),
        WARNING("warning"),
        SWITCH_ON("switch_on"),
    }

    private val audioExt = setOf("mp3", "ogg", "m4a", "wav", "aac", "opus")

    /** The chosen language first, then Arabic, then English. */
    fun clips(context: Context, language: String, category: Category): List<String> =
        listOf(language, "ar", "en").distinct()
            .firstNotNullOfOrNull { lang -> list(context, lang, category).takeIf { it.isNotEmpty() } }
            .orEmpty()

    fun random(context: Context, language: String, category: Category): String? =
        clips(context, language, category).randomOrNull()

    /**
     * The light-switch click for the given direction. Files in switch_on/ whose name
     * has the word "off" (e.g. light_switch_off.mp3) are the off sound; the others are the on sound. Null when missing.
     */
    fun switchClip(context: Context, language: String, on: Boolean): String? =
        clips(context, language, Category.SWITCH_ON)
            .filter { isOffClip(it) != on }
            .randomOrNull()

    private fun isOffClip(path: String): Boolean =
        path.substringAfterLast('/').substringBeforeLast('.').lowercase()
            .split('_', '-', ' ', '.').contains("off")

    private fun list(context: Context, language: String, category: Category): List<String> {
        val dir = "voices/$language/${category.dir}"
        return runCatching { context.assets.list(dir).orEmpty() }.getOrDefault(emptyArray())
            .filter { it.substringAfterLast('.', "").lowercase() in audioExt }
            .map { "$dir/$it" }
    }
}
