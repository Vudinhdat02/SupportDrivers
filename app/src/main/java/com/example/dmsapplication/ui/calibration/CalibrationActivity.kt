// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.calibration

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.dmsapplication.R
import com.example.dmsapplication.databinding.ActivityCalibrationBinding
import com.example.dmsapplication.drive.DriveSession
import com.example.dmsapplication.ml.DriverProfile
import com.example.dmsapplication.ui.drive.DriveActivity
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Three short steps: look ahead with open eyes, close the eyes, open the mouth wide.
 * Each step records three seconds of measurements for [DriverProfile].
 */
class CalibrationActivity : AppCompatActivity() {
    private enum class Step(val title: Int, val text: Int) {
        LOOK_AHEAD(R.string.calibration_step1_title, R.string.calibration_step1_text),
        CLOSE_EYES(R.string.calibration_step2_title, R.string.calibration_step2_text),
        OPEN_MOUTH(R.string.calibration_step3_title, R.string.calibration_step3_text)
    }

    private lateinit var binding: ActivityCalibrationBinding
    private lateinit var meter: FaceMeter
    private lateinit var cameraExecutor: ExecutorService
    private var step = Step.LOOK_AHEAD
    private var timer: CountDownTimer? = null
    private val results = CalibrationResults()
    private val beep = ToneGenerator(AudioManager.STREAM_MUSIC, 80)

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (DriveSession.isRunning.value) {
            Toast.makeText(this, R.string.calibration_end_trip_first, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        enableEdgeToEdge()
        binding = ActivityCalibrationBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.calibrationRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val padding = (20 * resources.displayMetrics.density).toInt()
            view.setPadding(bars.left + padding, bars.top + padding, bars.right + padding, bars.bottom + padding)
            insets
        }
        cameraExecutor = Executors.newSingleThreadExecutor()
        meter = FaceMeter(this)
        binding.btnClose.setOnClickListener { finish() }
        binding.btnStep.setOnClickListener { measureStep() }
        showStep()

        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) startCamera() else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    private fun showStep() {
        binding.tvStep.text = getString(R.string.calibration_step_counter, step.ordinal + 1, Step.entries.size)
        binding.stepProgress.setProgressCompat(step.ordinal + 1, true)
        binding.tvInstructionTitle.setText(step.title)
        binding.tvInstruction.setText(step.text)
        binding.btnStep.setText(R.string.calibration_measure)
        binding.btnStep.isEnabled = true
    }

    private fun measureStep() {
        binding.btnStep.isEnabled = false
        binding.btnStep.setText(R.string.calibration_counting)
        binding.tvCountdown.visibility = View.VISIBLE
        meter.startRecording()
        timer = object : CountDownTimer(STEP_MS, 1_000L) {
            override fun onTick(millisUntilFinished: Long) {
                binding.tvCountdown.text = ((millisUntilFinished + 999) / 1000).toString()
            }

            override fun onFinish() {
                // A beep tells the driver the step is over, even with the eyes closed.
                beep.startTone(ToneGenerator.TONE_PROP_BEEP, 200)
                binding.tvCountdown.visibility = View.GONE
                finishStep(meter.stopRecording())
            }
        }.start()
    }

    private fun finishStep(samples: List<FaceMeter.Sample>) {
        if (samples.size < MIN_SAMPLES) {
            Toast.makeText(this, R.string.calibration_no_face, Toast.LENGTH_LONG).show()
            showStep()
            return
        }
        when (step) {
            Step.LOOK_AHEAD -> results.lookAhead = samples
            Step.CLOSE_EYES -> results.eyesClosed = samples
            Step.OPEN_MOUTH -> results.mouthOpen = samples
        }
        val retry = when {
            step == Step.CLOSE_EYES && !results.eyesClearlyClosed() -> R.string.calibration_eyes_not_closed
            step == Step.OPEN_MOUTH && !results.mouthClearlyOpen() -> R.string.calibration_mouth_not_open
            else -> null
        }
        if (retry != null) {
            Toast.makeText(this, retry, Toast.LENGTH_LONG).show()
            showStep()
            return
        }
        val next = Step.entries.getOrNull(step.ordinal + 1)
        if (next == null) saveAndClose() else {
            step = next
            showStep()
        }
    }

    private fun saveAndClose() {
        DriverProfile(this).save(
            head = results.averageHead(),
            openEar = results.openEar(),
            closedEar = results.closedEar(),
            yawnMar = results.yawnMar()
        )
        Toast.makeText(this, R.string.calibration_saved, Toast.LENGTH_SHORT).show()
        if (intent.getBooleanExtra(EXTRA_START_DRIVE, false)) DriveActivity.open(this)
        finish()
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(binding.viewFinder.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also { it.setAnalyzer(cameraExecutor, meter) }
            val provider = providerFuture.get()
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        timer?.cancel()
        beep.release()
        if (::cameraExecutor.isInitialized) {
            // Closed on the camera thread so a frame that is still being analysed finishes first.
            cameraExecutor.execute { meter.close() }
            cameraExecutor.shutdown()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_START_DRIVE = "start_drive"
        private const val STEP_MS = 3_000L
        private const val MIN_SAMPLES = 10
    }
}
