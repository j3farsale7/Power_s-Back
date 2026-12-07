package com.jaafarsaleh.powersback.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.net.toUri
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.data.Settings
import com.jaafarsaleh.powersback.data.SoundMode

/**
 * Plays the alarm on the ALARM audio stream so it rings through silent mode and
 * (by default) Do Not Disturb. Must be used from the main thread.
 */
class AlarmPlayer(context: Context) {
    companion object {
        /** Hard limit for one ringing session, whatever the settings say. */
        const val MAX_RING_MS = 10 * 60_000L

        /** Pause between two power-back clips. */
        private const val CLIP_GAP_MS = 700L
    }

    private val ctx = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var active = false
    private var vibrating = false
    private var warningPlaying = false

    /** Shuffled power-back clips still to play in this round. */
    private val queue = ArrayDeque<String>()
    private var lastClip: String? = null

    private val alarmAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val mediaAttrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /**
     * Starts the alarm according to the user's sound settings. Voice mode plays the
     * power-back clips one after another in random order. Everything stops on [stop]
     * or after [MAX_RING_MS] at the latest.
     */
    fun start(s: Settings) {
        stop()
        active = true
        handler.postDelayed({ stop() }, MAX_RING_MS)
        if (s.vibrate) startVibration()
        when (s.soundMode) {
            SoundMode.VOICE -> {
                val clips = VoicePool.clips(ctx, s.voiceLanguage, VoicePool.Category.POWER_BACK)
                if (clips.isNotEmpty()) voiceLoop(clips) else playUriLooping(phoneRingtone())
            }
            // The ring from the marketing videos. OGG loops with no gap (MP3 would leave one).
            SoundMode.VIDEO_RING -> playUriLooping("android.resource://${ctx.packageName}/${R.raw.power_back_ring}".toUri())
            SoundMode.RINGTONE -> playUriLooping(s.ringtoneUri?.toUri())
            SoundMode.CUSTOM -> playUriLooping(s.customSoundUri?.toUri())
        }
    }

    /** One-shot "ringing in 30 seconds" warning. */
    fun playWarning(s: Settings) {
        stop()
        val clip = if (s.soundMode == SoundMode.VOICE)
            VoicePool.random(ctx, s.voiceLanguage, VoicePool.Category.WARNING) else null
        val started = clip != null && playAsset(clip, alarmAttrs) { warningPlaying = false }
        if (!started) {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
            if (!playUriOnce(uri, alarmAttrs) { warningPlaying = false }) return
        }
        warningPlaying = true
    }

    /** Cuts the warning off immediately (touch, leaving the app, screen off). No-op otherwise. */
    fun stopWarning() {
        if (warningPlaying) stop()
    }

    /** Plays the light-switch click for turning the main switch on or off, if the clip exists. */
    fun playSwitch(language: String, on: Boolean) {
        val clip = VoicePool.switchClip(ctx, language, on) ?: return
        stop()
        playAsset(clip, mediaAttrs) {}
    }

    fun stop() {
        active = false
        warningPlaying = false
        queue.clear()
        handler.removeCallbacksAndMessages(null)
        player?.let {
            runCatching { it.stop() }
            it.release()
        }
        player = null
        if (vibrating) {
            vibrator()?.cancel()
            vibrating = false
        }
    }

    /**
     * Plays the clips back to back in a random order: every clip once per round, then a
     * new shuffle (never repeating the clip that just played). A clip that can't be played
     * is skipped; if none of them can be played, the phone's ringtone takes over.
     */
    private fun voiceLoop(clips: List<String>, failures: Int = 0) {
        if (!active) return
        if (failures >= clips.size) {
            playUriLooping(phoneRingtone())
            return
        }
        val clip = nextClip(clips)
        val ok = playAsset(clip, alarmAttrs) {
            handler.postDelayed({ voiceLoop(clips) }, CLIP_GAP_MS)
        }
        if (!ok) voiceLoop(clips, failures + 1)
    }

    private fun nextClip(clips: List<String>): String {
        if (queue.isEmpty()) {
            val round = clips.shuffled().toMutableList()
            if (round.size > 1 && round.first() == lastClip) round.add(round.removeAt(0))
            queue.addAll(round)
        }
        return queue.removeFirst().also { lastClip = it }
    }

    /** The phone's own ringtone: the fallback when no voice clip can be played. */
    private fun phoneRingtone(): Uri? = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

    private fun playAsset(path: String, attrs: AudioAttributes, onDone: () -> Unit): Boolean {
        val mp = MediaPlayer()
        return try {
            ctx.assets.openFd(path).use { afd ->
                mp.setAudioAttributes(attrs)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.setOnCompletionListener {
                it.release()
                if (player === it) player = null
                onDone()
            }
            mp.prepare()
            mp.start()
            player = mp
            true
        } catch (_: Exception) {
            mp.release()
            false
        }
    }

    /** Loops [uri], falling back to the default alarm, then the default ringtone. */
    private fun playUriLooping(uri: Uri?) {
        val candidates = listOfNotNull(
            uri,
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (u in candidates) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(alarmAttrs)
                mp.setDataSource(ctx, u)
                mp.isLooping = true
                mp.prepare()
                mp.start()
                player = mp
                return
            } catch (_: Exception) {
                mp.release() // try the next one
            }
        }
    }

    private fun playUriOnce(uri: Uri, attrs: AudioAttributes, onDone: () -> Unit): Boolean {
        val mp = MediaPlayer()
        return try {
            mp.setAudioAttributes(attrs)
            mp.setDataSource(ctx, uri)
            mp.setOnCompletionListener {
                it.release()
                if (player === it) player = null
                onDone()
            }
            mp.prepare()
            mp.start()
            player = mp
            true
        } catch (_: Exception) {
            mp.release()
            false
        }
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Vibrator::class.java)
        }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        val v = vibrator() ?: return
        val pattern = longArrayOf(0, 800, 600)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(pattern, 0), alarmAttrs)
        } else {
            v.vibrate(pattern, 0, alarmAttrs)
        }
        vibrating = true
    }
}
