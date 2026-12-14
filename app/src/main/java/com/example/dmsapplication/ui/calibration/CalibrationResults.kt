// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.calibration

import com.example.dmsapplication.ml.math.HeadPoseEstimator

class CalibrationResults {
    var lookAhead: List<FaceMeter.Sample> = emptyList()
    var eyesClosed: List<FaceMeter.Sample> = emptyList()
    var mouthOpen: List<FaceMeter.Sample> = emptyList()

    fun averageHead() = HeadPoseEstimator.HeadAngles(
        yaw = lookAhead.map { it.head.yaw }.average().toFloat(),
        pitch = lookAhead.map { it.head.pitch }.average().toFloat()
    )

    fun openEar(): Float = lookAhead.map { it.ear }.average().toFloat()

    // The first frames of the step still show the eyes closing, so only the lower half counts.
    fun closedEar(): Float = eyesClosed.map { it.ear }.sorted().take(eyesClosed.size / 2 + 1).average().toFloat()

    fun yawnMar(): Float = mouthOpen.maxOfOrNull { it.mar } ?: 0f

    // Without a clear gap between the two steps the personal thresholds would sit on top of
    // the normal face and raise false alarms, so such a step has to be measured again.
    fun eyesClearlyClosed(): Boolean = closedEar() < openEar() * 0.75f

    fun mouthClearlyOpen(): Boolean = yawnMar() > lookAhead.map { it.mar }.average().toFloat() + 0.15f
}
