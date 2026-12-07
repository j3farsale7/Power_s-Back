package com.jaafarsaleh.powersback.core

import androidx.annotation.StringRes
import com.jaafarsaleh.powersback.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The steps of the flowchart in the spec. */
enum class Stage(@param:StringRes val label: Int) {
    OFF(R.string.status_off),
    ACTIVATED(R.string.status_activated),
    WAITING_FOR_OUTAGE(R.string.status_waiting),
    ARMED(R.string.status_armed),
    CONFIRMING(R.string.status_confirming),
    COUNTDOWN(R.string.status_countdown),
    RINGING(R.string.status_ringing),
    SNOOZED(R.string.status_snoozed),
}

data class MonitorStatus(
    val stage: Stage = Stage.OFF,
    val cyclesLeft: Int = 0,
    /** Start of the outage currently being timed, or 0. */
    val outageStart: Long = 0,
    /** End of the current timed step (confirmation, countdown, snooze), or 0. */
    val deadline: Long = 0,
)

/** Live status published by the service and observed by the UI, tile and alarm screen. */
object Monitor {
    internal val mutable = MutableStateFlow(MonitorStatus())
    val status: StateFlow<MonitorStatus> get() = mutable
}
