// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ml.analyzer

import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult

data class FaceReading(
    val faceFound: Boolean,
    val eyesClosedTooLong: Boolean,
    val eyesOpen: Boolean,
    val headTurnedTooLong: Boolean,
    val faceLostTooLong: Boolean,
    val yawnStarted: Boolean,
    val tooDark: Boolean,
    val result: FaceLandmarkerResult?
)
