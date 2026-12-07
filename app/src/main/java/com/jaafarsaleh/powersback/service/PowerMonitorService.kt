package com.jaafarsaleh.powersback.service

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.core.Monitor
import com.jaafarsaleh.powersback.core.MonitorStatus
import com.jaafarsaleh.powersback.core.PowerSwitch
import com.jaafarsaleh.powersback.core.Stage
import com.jaafarsaleh.powersback.core.batteryInfo
import com.jaafarsaleh.powersback.data.Outage
import com.jaafarsaleh.powersback.data.OutageLog
import com.jaafarsaleh.powersback.data.Prefs
import com.jaafarsaleh.powersback.data.Settings
import com.jaafarsaleh.powersback.data.UploadQueue
import com.jaafarsaleh.powersback.net.Server
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Runs only while the main switch is on. Implements the flowchart from the spec:
 *
 * Activated → charging? → Waiting for an outage ─(unplugged)→ Armed
 * Armed ─(plugged)→ Confirming ─(held for delay)→ Power confirmed → (not in use) Ring
 *                             └(unplugged: flicker)→ Armed            (in use: screen on + unlocked) Countdown → Ring / Skip
 * After the alarm: count the cycle, switch off at zero, otherwise back to "charging?".
 */
class PowerMonitorService : Service() {

    companion object {
        const val ACTION_START = "com.jaafarsaleh.powersback.START"
        const val ACTION_STOP = "com.jaafarsaleh.powersback.STOP"
        const val ACTION_SKIP = "com.jaafarsaleh.powersback.SKIP"
        const val ACTION_STOP_ALARM = "com.jaafarsaleh.powersback.STOP_ALARM"
        const val ACTION_SNOOZE = "com.jaafarsaleh.powersback.SNOOZE"
        const val ACTION_SILENCE_WARNING = "com.jaafarsaleh.powersback.SILENCE_WARNING"
        private const val EXTRA_FRESH = "fresh"

        /** Ignore a remote "power's back" if we confirmed power this recently. */
        private const val REMOTE_DEDUPE_MS = 10 * 60_000L

        /** Minimum wait after plugging in before deciding, so the phone's charging sound/animation finishes. */
        private const val SETTLE_MS = 1_000L

        /** A SCREEN_ON this close to POWER_CONNECTED is treated as caused by the charger. */
        private const val CHARGER_WAKE_BEFORE_MS = 2_000L
        private const val CHARGER_WAKE_AFTER_MS = 3_000L

        /** A USER_PRESENT this long after SCREEN_ON is a real unlock, not the automatic one on "None" phones. */
        private const val UNLOCK_GAP_MS = 1_500L

        fun start(context: Context, fresh: Boolean) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, PowerMonitorService::class.java)
                    .setAction(ACTION_START)
                    .putExtra(EXTRA_FRESH, fresh),
            )
        }

        /**
         * Cuts the countdown warning sound short (the countdown itself keeps going), so the
         * user never has to sit through it. Only talks to the service during a countdown.
         */
        fun silenceWarning(context: Context) {
            if (Monitor.status.value.stage == Stage.COUNTDOWN) send(context, ACTION_SILENCE_WARNING)
        }

        fun send(context: Context, action: String) {
            runCatching { context.startService(Intent(context, PowerMonitorService::class.java).setAction(action)) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var running = false
    private var stage = Stage.OFF
    private var stageJob: Job? = null
    private var settingsJob: Job? = null
    private var lastUnplugAt = 0L

    // Screen tracking (SystemClock.elapsedRealtime), used to tell "the charger lit the screen"
    // apart from "someone is using the phone". See isPhoneInUse().
    private var lastPlugAt = 0L
    private var lastScreenOnAt = 0L
    private var lastUserPresentAt = 0L
    private var receiverRegistered = false

    private lateinit var player: AlarmPlayer
    private var homeShare: HomeShare? = null
    private var stageLock: PowerManager.WakeLock? = null
    private var listenLock: PowerManager.WakeLock? = null

    private val settings: Settings get() = Prefs.settings.value
    private val powerManager by lazy { getSystemService(PowerManager::class.java) }
    private val keyguardManager by lazy { getSystemService(KeyguardManager::class.java) }

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> onPowerConnected()
                Intent.ACTION_POWER_DISCONNECTED -> onPowerDisconnected()
                Intent.ACTION_SCREEN_ON -> lastScreenOnAt = SystemClock.elapsedRealtime()
                Intent.ACTION_SCREEN_OFF -> if (stage == Stage.COUNTDOWN) player.stopWarning()
                Intent.ACTION_USER_PRESENT -> lastUserPresentAt = SystemClock.elapsedRealtime()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        player = AlarmPlayer(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (!goForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (action == ACTION_STOP || !Prefs.switchOn.value) {
            turnOff()
            return START_NOT_STICKY
        }
        if (!running) begin(fresh = action == ACTION_START && intent?.getBooleanExtra(EXTRA_FRESH, false) == true)
        when (action) {
            ACTION_SKIP -> skip()
            ACTION_STOP_ALARM -> stopAlarm()
            ACTION_SNOOZE -> snooze()
            ACTION_SILENCE_WARNING -> if (stage == Stage.COUNTDOWN) player.stopWarning()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        // Killed by the system or stopped: release everything but leave the switch alone,
        // so START_STICKY / the app / a reboot can resume.
        cleanup()
        scope.cancel()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- lifecycle

    private fun goForeground(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, Notifications.ID_STATUS, Notifications.status(this, Monitor.status.value), type)
        true
    } catch (_: Exception) {
        false
    }

    private fun begin(fresh: Boolean) {
        running = true
        val restoredStage = Prefs.savedStage
        if (fresh) {
            Prefs.cyclesLeft = settings.cycles
            Prefs.outageStart = 0
        }
        lastUnplugAt = 0

        ContextCompat.registerReceiver(
            this, powerReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            },
            ContextCompat.RECEIVER_EXPORTED, // protected system broadcasts
        )
        receiverRegistered = true

        settingsJob = scope.launch {
            Prefs.settings.map { it.broadcast }.distinctUntilChanged().collect { setHomeShare(it) }
        }

        setStage(Stage.ACTIVATED)
        // If we were mid-outage before a reboot or process death, keep timing it.
        val resumeOutage = !fresh && Prefs.outageStart > 0 &&
            (restoredStage == Stage.ARMED.name || restoredStage == Stage.CONFIRMING.name)
        checkPower(resumeOutage)
        Server.sync()
    }

    private fun turnOff() {
        Prefs.setSwitchOn(false)
        Prefs.outageStart = 0
        Prefs.savedStage = null
        cleanup()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanup() {
        running = false
        stageJob?.cancel()
        settingsJob?.cancel()
        player.stop()
        setHomeShare(false)
        releaseStageLock()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(powerReceiver) }
            receiverRegistered = false
        }
        Notifications.cancel(this, Notifications.ID_ALARM)
        Notifications.cancel(this, Notifications.ID_COUNTDOWN)
        stage = Stage.OFF
        Monitor.mutable.value = MonitorStatus(Stage.OFF, Prefs.cyclesLeft)
        PowerSwitch.refreshTile(this)
    }

    // ---------------------------------------------------------------- flowchart

    /** Step 2: is the phone charging? */
    private fun checkPower(resumeOutage: Boolean = false) {
        cancelStageJob()
        if (isCharging()) {
            if (resumeOutage) startConfirm() else setStage(Stage.WAITING_FOR_OUTAGE)
        } else {
            arm()
        }
    }

    /** Step 3: armed, timing the outage, waiting for charging to start. */
    private fun arm() {
        cancelStageJob()
        releaseStageLock()
        if (Prefs.outageStart == 0L) {
            Prefs.outageStart = if (lastUnplugAt > 0 && lastUnplugAt > Prefs.lastConfirmedAt) lastUnplugAt
            else System.currentTimeMillis()
        }
        setStage(Stage.ARMED)
    }

    private fun onPowerDisconnected() {
        lastUnplugAt = System.currentTimeMillis()
        when (stage) {
            Stage.WAITING_FOR_OUTAGE -> arm()
            Stage.CONFIRMING -> arm() // flicker: back to step 3, keep the original outage start
            else -> Unit
        }
    }

    private fun onPowerConnected() {
        lastPlugAt = SystemClock.elapsedRealtime()
        if (stage == Stage.ARMED) startConfirm()
    }

    /** Steps 4–5: charging must last the whole confirmation delay. */
    private fun startConfirm() {
        cancelStageJob()
        // Never decide sooner than SETTLE_MS after plugging in: lets the phone's own charging
        // sound/animation finish first, and lets the charger's SCREEN_ON broadcast arrive.
        val delayMs = maxOf(settings.confirmDelaySec * 1000L, SETTLE_MS)
        acquireStageLock(delayMs + 60_000)
        setStage(Stage.CONFIRMING, System.currentTimeMillis() + delayMs)
        stageJob = scope.launch {
            delay(delayMs)
            if (isCharging()) powerConfirmed(remoteOutageStart = null) else arm()
        }
    }

    /**
     * Step 6–7: power confirmed, either by our own charger (remoteOutageStart == null)
     * or by another phone on the home Wi-Fi.
     */
    private fun powerConfirmed(remoteOutageStart: Long?) {
        cancelStageJob()
        val now = System.currentTimeMillis()
        val isRemote = remoteOutageStart != null

        if (!isRemote) {
            val start = Prefs.outageStart
            if (start > 0) {
                val outage = Outage(start, now)
                OutageLog.add(outage)
                if (settings.shareData) UploadQueue.add(outage, settings.city)
            }
            if (settings.broadcast) HomeShare.send(this, start)
        } else if (remoteOutageStart > 0) {
            // Keep a local copy of the sensor phone's outage, but don't upload it (the sensor does).
            OutageLog.add(Outage(remoteOutageStart, now))
        }
        Prefs.outageStart = 0
        Prefs.lastConfirmedAt = now
        // Give the router and ISP a moment to come back before talking to the server.
        Server.syncLater(90_000)

        if (isPhoneInUse() && settings.skipCountdownSec > 0) countdown() else ring()
    }

    /**
     * "In use" means the screen is on AND unlocked. Screen-on alone isn't enough: most phones
     * light the lock screen for a few seconds when a charger is connected, which is exactly
     * the moment the power comes back (especially with a short or zero confirmation delay).
     */
    private fun isPhoneInUse(): Boolean =
        powerManager.isInteractive && !keyguardManager.isKeyguardLocked && !chargerLitScreen()

    /**
     * True when the current screen-on was caused by plugging in and nobody has taken over since.
     * Needed for phones with no lock screen ("None"), where the keyguard check can't help.
     *  - the screen turned on right around the plug-in moment, and
     *  - nobody unlocked the phone afterwards (on "None" phones USER_PRESENT fires together with
     *    SCREEN_ON, so only a later one counts as a real unlock), and
     *  - the screen hasn't outlived its normal timeout (if it has, someone kept it awake).
     */
    private fun chargerLitScreen(): Boolean {
        if (lastPlugAt == 0L || lastScreenOnAt == 0L) return false
        val sincePlug = lastScreenOnAt - lastPlugAt
        if (sincePlug < -CHARGER_WAKE_BEFORE_MS || sincePlug > CHARGER_WAKE_AFTER_MS) return false
        if (lastUserPresentAt > lastScreenOnAt + UNLOCK_GAP_MS) return false
        val timeoutMs = android.provider.Settings.System.getLong(
            contentResolver, android.provider.Settings.System.SCREEN_OFF_TIMEOUT, 30_000L,
        )
        return SystemClock.elapsedRealtime() - lastScreenOnAt < timeoutMs
    }

    /** Phone is in use (screen on and unlocked): warn and give the user a chance to skip. */
    private fun countdown() {
        val sec = settings.skipCountdownSec
        val deadline = System.currentTimeMillis() + sec * 1000L
        acquireStageLock(sec * 1000L + 60_000)
        setStage(Stage.COUNTDOWN, deadline)
        Notifications.showCountdown(this, deadline, sec)
        player.playWarning(settings)
        stageJob = scope.launch {
            delay(sec * 1000L)
            ring()
        }
    }

    private fun skip() {
        if (stage != Stage.COUNTDOWN) return
        cancelStageJob()
        player.stop()
        Notifications.cancel(this, Notifications.ID_COUNTDOWN)
        afterCycle(counted = false)
    }

    private fun ring() {
        cancelStageJob()
        Notifications.cancel(this, Notifications.ID_COUNTDOWN)
        val maxMs = (settings.maxRingMin * 60_000L).coerceIn(60_000L, AlarmPlayer.MAX_RING_MS)
        acquireStageLock(maxMs + 60_000)
        setStage(Stage.RINGING)
        player.start(settings)
        Notifications.showAlarm(this, settings.snoozeMin > 0)
        stageJob = scope.launch {
            delay(maxMs)
            stopAlarm() // maximum ring time reached; it did ring, so the cycle counts
        }
    }

    private fun snooze() {
        if (stage != Stage.RINGING) return
        val min = settings.snoozeMin
        if (min <= 0) {
            stopAlarm()
            return
        }
        cancelStageJob()
        player.stop()
        Notifications.cancel(this, Notifications.ID_ALARM)
        val ms = min * 60_000L
        acquireStageLock(ms + 60_000)
        setStage(Stage.SNOOZED, System.currentTimeMillis() + ms)
        stageJob = scope.launch {
            delay(ms)
            ring()
        }
    }

    private fun stopAlarm() {
        if (stage != Stage.RINGING && stage != Stage.SNOOZED) return
        cancelStageJob()
        player.stop()
        Notifications.cancel(this, Notifications.ID_ALARM)
        afterCycle(counted = true)
    }

    /** Step 8: count the cycle only if the alarm actually rang. */
    private fun afterCycle(counted: Boolean) {
        releaseStageLock()
        if (counted && Prefs.cyclesLeft > 0) {
            Prefs.cyclesLeft -= 1
            if (Prefs.cyclesLeft == 0) {
                val localized = AppLanguage.wrap(this)
                Notifications.showInfo(
                    this,
                    localized.getString(R.string.notif_cycles_done_title),
                    localized.getString(R.string.notif_cycles_done_text),
                )
                turnOff()
                return
            }
        }
        checkPower()
    }

    private fun onRemotePowerBack(outageStart: Long) {
        if (!running) return
        if (stage == Stage.COUNTDOWN || stage == Stage.RINGING || stage == Stage.SNOOZED) return
        if (System.currentTimeMillis() - Prefs.lastConfirmedAt < REMOTE_DEDUPE_MS) return
        powerConfirmed(remoteOutageStart = outageStart)
    }

    // ---------------------------------------------------------------- helpers

    private fun setStage(newStage: Stage, deadline: Long = 0) {
        stage = newStage
        Prefs.savedStage = newStage.name
        val status = MonitorStatus(newStage, Prefs.cyclesLeft, Prefs.outageStart, deadline)
        Monitor.mutable.value = status
        getSystemService(android.app.NotificationManager::class.java)
            .notify(Notifications.ID_STATUS, Notifications.status(this, status))
        PowerSwitch.refreshTile(this)
    }

    private fun cancelStageJob() {
        stageJob?.cancel()
        stageJob = null
    }

    private fun isCharging() = batteryInfo().pluggedIn

    /**
     * While home sharing is on we hold a partial wake lock so the CPU can receive
     * the UDP packet while the screen is off. This is the main battery cost of
     * the feature, which is why it is opt-in.
     */
    @SuppressLint("WakelockTimeout")
    private fun setHomeShare(enabled: Boolean) {
        if (enabled && running) {
            if (homeShare == null) {
                homeShare = HomeShare(this) { start -> scope.launch { onRemotePowerBack(start) } }
                    .also { it.start() }
                listenLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "powersback:listen")
                    .apply { setReferenceCounted(false); acquire() }
            }
        } else {
            homeShare?.stop()
            homeShare = null
            listenLock?.let { if (it.isHeld) it.release() }
            listenLock = null
        }
    }

    private fun acquireStageLock(timeoutMs: Long) {
        releaseStageLock()
        stageLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "powersback:stage")
            .apply { setReferenceCounted(false); acquire(timeoutMs) }
    }

    private fun releaseStageLock() {
        stageLock?.let { if (it.isHeld) it.release() }
        stageLock = null
    }
}
