// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import com.example.dmsapplication.ml.analyzer.FaceReading

enum class MonitorState(val status: DriverStatus) {
    NORMAL(DriverStatus.AWAKE),
    NO_FACE(DriverStatus.NO_FACE),
    DROWSY_L1(DriverStatus.DROWSY),
    DROWSY_L2(DriverStatus.DROWSY),
    YAWN(DriverStatus.YAWNING),
    HEAD_TURNED(DriverStatus.DISTRACTED)
}

/**
 * Decides the monitor state from one camera reading at a time.
 * The only timers are the time spent in the current state and the time the driver has looked
 * fine again; both start over whenever the state changes, so no state can get stuck.
 */
class MonitorStateMachine {
    var state = MonitorState.NORMAL
        private set
    private var enteredAt = 0L
    private var fineSince = 0L

    fun reset() {
        state = MonitorState.NORMAL
        enteredAt = 0L
        fineSince = 0L
    }

    fun next(reading: FaceReading, now: Long): MonitorState {
        val target = when (state) {
            MonitorState.NORMAL -> problemIn(reading) ?: MonitorState.NORMAL
            MonitorState.YAWN -> problemIn(reading)
                ?: if (now - enteredAt < YAWN_SHOWN_MS) MonitorState.YAWN else MonitorState.NORMAL
            MonitorState.NO_FACE -> when {
                reading.eyesClosedTooLong -> MonitorState.DROWSY_L1
                recovered(reading.faceFound && !reading.eyesClosedTooLong, now, FACE_BACK_MS) -> MonitorState.NORMAL
                else -> MonitorState.NO_FACE
            }
            MonitorState.DROWSY_L1, MonitorState.DROWSY_L2 -> when {
                reading.faceLostTooLong -> MonitorState.NO_FACE
                // A blink is shorter than the closed-eyes limit, so it does not restart the wait.
                recovered(reading.faceFound && !reading.eyesClosedTooLong, now, EYES_BACK_MS) -> MonitorState.NORMAL
                fineSince == 0L && state == MonitorState.DROWSY_L1 && now - enteredAt >= ESCALATE_MS -> MonitorState.DROWSY_L2
                else -> state
            }
            MonitorState.HEAD_TURNED -> when {
                reading.faceLostTooLong -> MonitorState.NO_FACE
                reading.eyesClosedTooLong -> MonitorState.DROWSY_L1
                recovered(reading.faceFound && !reading.headTurnedTooLong, now, HEAD_BACK_MS) -> MonitorState.NORMAL
                else -> MonitorState.HEAD_TURNED
            }
        }
        if (target != state) {
            state = target
            enteredAt = now
            fineSince = 0L
        }
        return state
    }

    /** True while the driver already looks fine and the state is only waiting to be sure. */
    val recovering: Boolean get() = fineSince != 0L

    /** 0 = calm, 1 = first warning, 2 = repeating alarm. The alarm stops as soon as the driver looks fine. */
    fun level(now: Long): Int = if (recovering) 0 else when (state) {
        MonitorState.NORMAL, MonitorState.YAWN -> 0
        MonitorState.NO_FACE, MonitorState.DROWSY_L1 -> 1
        MonitorState.DROWSY_L2 -> 2
        MonitorState.HEAD_TURNED -> if (now - enteredAt >= ESCALATE_MS) 2 else 1
    }

    private fun problemIn(reading: FaceReading): MonitorState? = when {
        reading.faceLostTooLong -> MonitorState.NO_FACE
        reading.eyesClosedTooLong -> MonitorState.DROWSY_L1
        reading.headTurnedTooLong -> MonitorState.HEAD_TURNED
        reading.yawnStarted -> MonitorState.YAWN
        else -> null
    }

    private fun recovered(fine: Boolean, now: Long, needMs: Long): Boolean {
        if (!fine) {
            fineSince = 0L
            return false
        }
        if (fineSince == 0L) fineSince = now
        return now - fineSince >= needMs
    }

    private companion object {
        const val ESCALATE_MS = 3_000L
        const val YAWN_SHOWN_MS = 2_000L
        const val FACE_BACK_MS = 1_000L
        const val EYES_BACK_MS = 3_000L
        const val HEAD_BACK_MS = 1_000L
    }
}
