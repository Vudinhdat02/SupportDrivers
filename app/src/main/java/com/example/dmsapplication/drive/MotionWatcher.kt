// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * One accelerometer listener for two jobs: a very strong hit means a crash,
 * a shorter but firm push means harsh braking or acceleration.
 */
class MotionWatcher(
    context: Context,
    private val onCrash: () -> Unit,
    private val onHarshMove: () -> Unit
) : SensorEventListener {
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gravity = FloatArray(3)

    var watchHarshMoves = true

    private var crashSamples = 0
    private var lastCrashSampleNs = 0L
    private var lastCrashAt = 0L
    private var harshSinceNs = 0L
    private var lastHarshAt = 0L

    fun start() {
        accelerometer?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    fun stop() {
        sensors.unregisterListener(this)
        crashSamples = 0
        harshSinceNs = 0L
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        checkCrash(totalG(x, y, z), event.timestamp)
        checkHarshMove(x, y, z, event.timestamp)
    }

    private fun checkCrash(g: Float, timeNs: Long) {
        if (g < CRASH_G) {
            crashSamples = 0
            return
        }
        crashSamples = if (timeNs - lastCrashSampleNs <= SAMPLE_GAP_NS) crashSamples + 1 else 1
        lastCrashSampleNs = timeNs
        val now = SystemClock.elapsedRealtime()
        if (crashSamples >= CRASH_SAMPLES && now - lastCrashAt > CRASH_COOLDOWN_MS) {
            crashSamples = 0
            lastCrashAt = now
            onCrash()
        }
    }

    // A low-pass filter keeps the slowly changing gravity part, so what is left
    // is the car's own acceleration whatever way the phone is mounted.
    private fun checkHarshMove(x: Float, y: Float, z: Float, timeNs: Long) {
        gravity[0] = 0.9f * gravity[0] + 0.1f * x
        gravity[1] = 0.9f * gravity[1] + 0.1f * y
        gravity[2] = 0.9f * gravity[2] + 0.1f * z
        val g = totalG(x - gravity[0], y - gravity[1], z - gravity[2])
        if (!watchHarshMoves || g < HARSH_G) {
            harshSinceNs = 0L
            return
        }
        if (harshSinceNs == 0L) harshSinceNs = timeNs
        val now = SystemClock.elapsedRealtime()
        if (timeNs - harshSinceNs >= HARSH_HOLD_NS && now - lastHarshAt > HARSH_COOLDOWN_MS) {
            harshSinceNs = 0L
            lastHarshAt = now
            onHarshMove()
        }
    }

    private fun totalG(x: Float, y: Float, z: Float): Float =
        sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private companion object {
        const val CRASH_G = 4.5f
        const val CRASH_SAMPLES = 2
        const val SAMPLE_GAP_NS = 150_000_000L
        const val CRASH_COOLDOWN_MS = 30_000L
        const val HARSH_G = 0.4f
        const val HARSH_HOLD_NS = 300_000_000L
        const val HARSH_COOLDOWN_MS = 5_000L
    }
}
