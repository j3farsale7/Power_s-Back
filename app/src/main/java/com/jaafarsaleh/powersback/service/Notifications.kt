package com.jaafarsaleh.powersback.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.jaafarsaleh.powersback.R
import com.jaafarsaleh.powersback.core.AppLanguage
import com.jaafarsaleh.powersback.core.Monitor
import com.jaafarsaleh.powersback.core.MonitorStatus
import com.jaafarsaleh.powersback.core.Stage
import com.jaafarsaleh.powersback.data.INFINITE_CYCLES
import com.jaafarsaleh.powersback.ui.AlarmActivity
import com.jaafarsaleh.powersback.ui.MainActivity
import java.text.DateFormat
import java.util.Date

object Notifications {
    const val CH_STATUS = "status"
    const val CH_ALARM = "alarm"
    const val CH_COUNTDOWN = "countdown"
    const val CH_INFO = "info"

    const val ID_STATUS = 1
    const val ID_ALARM = 2
    const val ID_COUNTDOWN = 3
    const val ID_INFO = 4

    /** Also renames existing channels after a language change. */
    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val ctx = AppLanguage.wrap(context)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CH_STATUS, ctx.getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = ctx.getString(R.string.channel_status_desc)
                    setShowBadge(false)
                },
                // Sound comes from AlarmPlayer on the alarm stream, so the channels are silent.
                NotificationChannel(
                    CH_ALARM, ctx.getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = ctx.getString(R.string.channel_alarm_desc)
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
                NotificationChannel(
                    CH_COUNTDOWN, ctx.getString(R.string.channel_countdown), NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = ctx.getString(R.string.channel_countdown_desc)
                    setSound(null, null)
                    enableVibration(false)
                },
                NotificationChannel(
                    CH_INFO, ctx.getString(R.string.channel_info), NotificationManager.IMPORTANCE_DEFAULT
                ),
            )
        )
    }

    /** Redraws the permanent notification, if there is one, in the current language. */
    fun refreshStatus(context: Context) {
        val s = Monitor.status.value
        if (s.stage != Stage.OFF) nm(context).notify(ID_STATUS, status(context, s))
    }

    fun status(context: Context, s: MonitorStatus): Notification {
        val ctx = AppLanguage.wrap(context)
        val text = buildString {
            append(ctx.getString(s.stage.label))
            if (s.stage == Stage.SNOOZED && s.deadline > 0) {
                append(" · ")
                append(ctx.getString(R.string.notif_snoozed_until, time(s.deadline)))
            }
        }
        val cycles = if (s.cyclesLeft == INFINITE_CYCLES) ctx.getString(R.string.infinity)
        else AppLanguage.number(s.cyclesLeft)

        val b = NotificationCompat.Builder(ctx, CH_STATUS)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(text)
            .setContentText(ctx.getString(R.string.notif_cycles_left, cycles))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(ctx))
        if (s.stage == Stage.SNOOZED) {
            b.addAction(0, ctx.getString(R.string.action_stop), service(ctx, PowerMonitorService.ACTION_STOP_ALARM))
        }
        b.addAction(0, ctx.getString(R.string.action_turn_off), service(ctx, PowerMonitorService.ACTION_STOP))
        return b.build()
    }

    fun showCountdown(context: Context, deadline: Long, seconds: Int) {
        val ctx = AppLanguage.wrap(context)
        val text = ctx.resources.getQuantityString(R.plurals.notif_countdown_text, seconds, seconds)
        val b = NotificationCompat.Builder(ctx, CH_COUNTDOWN)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(ctx.getString(R.string.notif_countdown_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setWhen(deadline)
            .setShowWhen(true)
            .setTimeoutAfter(seconds * 1000L + 2_000)
            .setOngoing(true)
            .setContentIntent(openApp(ctx))
            .addAction(0, ctx.getString(R.string.action_skip), service(ctx, PowerMonitorService.ACTION_SKIP))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            b.setUsesChronometer(true).setChronometerCountDown(true)
        }
        nm(ctx).notify(ID_COUNTDOWN, b.build())
    }

    fun showAlarm(context: Context, snoozeEnabled: Boolean) {
        val ctx = AppLanguage.wrap(context)
        val fullScreen = PendingIntent.getActivity(
            ctx, 10,
            Intent(ctx, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val b = NotificationCompat.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(ctx.getString(R.string.alarm_title))
            .setContentText(ctx.getString(R.string.alarm_subtitle))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .addAction(0, ctx.getString(R.string.action_stop), service(ctx, PowerMonitorService.ACTION_STOP_ALARM))
        if (snoozeEnabled) {
            b.addAction(0, ctx.getString(R.string.action_snooze), service(ctx, PowerMonitorService.ACTION_SNOOZE))
        }
        nm(ctx).notify(ID_ALARM, b.build())
    }

    fun showInfo(ctx: Context, title: String, text: String) {
        val n = NotificationCompat.Builder(ctx, CH_INFO)
            .setSmallIcon(R.drawable.ic_bolt)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        nm(ctx).notify(ID_INFO, n)
    }

    fun cancel(ctx: Context, id: Int) = nm(ctx).cancel(id)

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun service(ctx: Context, action: String) = PendingIntent.getService(
        ctx, action.hashCode(),
        Intent(ctx, PowerMonitorService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun time(ms: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))
}
