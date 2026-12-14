// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.drive

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.CountDownTimer
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.dmsapplication.R
import com.example.dmsapplication.alert.AlertPlayer
import com.example.dmsapplication.alert.AlertSpeaker
import com.example.dmsapplication.alert.CrashAlertWorker
import com.example.dmsapplication.alert.CrashCountdownActivity
import com.example.dmsapplication.alert.Notifications
import com.example.dmsapplication.alert.VoiceCommands
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.data.repository.StatsRepository
import com.example.dmsapplication.ml.DriverProfile
import com.example.dmsapplication.ml.analyzer.FaceAnalyzer
import com.example.dmsapplication.ml.analyzer.FaceReading
import com.example.dmsapplication.photos.EventPhoto
import com.example.dmsapplication.ui.HomeActivity
import com.example.dmsapplication.worker.SyncWorker
import com.google.firebase.auth.FirebaseAuth
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Runs one drive: camera and face analysis, GPS, motion sensors, alerts and the trip log.
 * As a foreground service it keeps working with the screen off or another app open.
 */
class DriveService : LifecycleService() {
    private val userId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    private lateinit var settings: DriveSettings
    private lateinit var profile: DriverProfile
    private lateinit var repository: StatsRepository
    private lateinit var recorder: TripRecorder
    private lateinit var speaker: AlertSpeaker
    private lateinit var player: AlertPlayer
    private lateinit var voice: VoiceCommands
    private lateinit var speedTracker: SpeedTracker
    private lateinit var motion: MotionWatcher
    private var hotspots: HotspotWatcher? = null
    private var faceLandmarker: FaceLandmarker? = null
    private var analyzer: FaceAnalyzer? = null
    private var cameraExecutor: ExecutorService? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var crashTimer: CountDownTimer? = null

    private var speedKmh = 0f
    private var previousSpeedKmh = 0f
    private var problem: DriverStatus? = null
    private var problemSince = 0L
    private var normalSince = 0L
    private var recordedThisEpisode = mutableSetOf<DriverStatus>()
    private var lastYawnAt = 0L
    private var faceMissingSince = 0L
    private val levelTwoTimes = ArrayDeque<Long>()
    private var stoppedSince = 0L
    private var nextBreakReminderAt = 0L
    private var lastSaveAt = 0L
    private var hadGpsFix = false

    override fun onCreate() {
        super.onCreate()
        settings = DriveSettings(this)
        profile = DriverProfile(this)
        repository = StatsRepository(this)
        recorder = TripRecorder(this, userId)
        speaker = AlertSpeaker(this) { DriveSession.showNotice(DriveNotice.VOICE_MISSING) }
        voice = VoiceCommands(this, ::onVoiceCommand)
        player = AlertPlayer(this, speaker, settings, onWarningSpoken = { voice.listen() }, isListening = { voice.isListening })
        speedTracker = SpeedTracker(this, ::onLocation)
        motion = MotionWatcher(this, onCrash = ::startCrashCountdown, onHarshMove = ::onHarshMove)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_CANCEL_CRASH -> cancelCrash()
            ACTION_SEND_CRASH_NOW -> sendCrashAlert()
            ACTION_STOP -> stopSelf()
            ACTION_APPLY_SETTINGS -> applySettings()
            else -> if (!DriveSession.isRunning.value) beginDrive()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        endDrive()
        super.onDestroy()
    }

    private fun beginDrive() {
        ServiceCompat.startForeground(this, Notifications.DRIVE_ID, driveNotification(), foregroundTypes())
        val startTime = System.currentTimeMillis()
        DriveSession.start(startTime)
        nextBreakReminderAt = SystemClock.elapsedRealtime() + BREAK_EVERY_MS
        lifecycleScope.launch {
            recorder.begin(startTime)
            if (settings.warnHotspots) hotspots = HotspotWatcher(repository.getDrowsyPlaces(userId))
        }
        motion.watchHarshMoves = settings.detectHarshDriving
        motion.start()
        if (settings.useGps && hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            speedTracker.start()
        } else {
            updateSpeed(0f, GpsState.OFF)
        }
        startCamera()
        player.announce(getString(R.string.voice_trip_started))
    }

    private fun endDrive() {
        if (!DriveSession.isRunning.value) return
        crashTimer?.cancel()
        speedTracker.stop()
        motion.stop()
        analyzer = null
        cameraProvider?.unbindAll()
        val landmarker = faceLandmarker
        // Closed on the camera thread so a frame that is still being analysed finishes first.
        val executor = cameraExecutor
        if (executor == null) {
            landmarker?.close()
        } else {
            executor.execute { landmarker?.close() }
            executor.shutdown()
        }
        player.release()
        speaker.shutdown()
        voice.release()
        recorder.setMonitoring(false)
        DriveSession.stop()
        val endTime = System.currentTimeMillis()
        lifecycleScope.launch(NonCancellable) { recorder.save(endTime) }
        SyncWorker.scheduleImmediate(this)
    }

    private fun startCamera() {
        if (!hasPermission(Manifest.permission.CAMERA)) return
        val landmarker = createFaceLandmarker() ?: return
        faceLandmarker = landmarker
        val executor = Executors.newSingleThreadExecutor().also { cameraExecutor = it }
        val faceAnalyzer = FaceAnalyzer(landmarker, profile) { reading ->
            lifecycleScope.launch(Dispatchers.Main) { onReading(reading) }
        }
        applySettings(faceAnalyzer)
        analyzer = faceAnalyzer

        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            if (!DriveSession.isRunning.value) return@addListener
            val preview = Preview.Builder().build()
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
                .also { it.setAnalyzer(executor, faceAnalyzer) }
            val provider = providerFuture.get().also { cameraProvider = it }
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
            DriveSession.setPreview(preview)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun createFaceLandmarker(): FaceLandmarker? = try {
        val options = FaceLandmarker.FaceLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath("face_landmarker.task").build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumFaces(1)
            .setMinFaceDetectionConfidence(0.5f)
            .setMinFacePresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build()
        FaceLandmarker.createFromOptions(this, options)
    } catch (e: Exception) {
        null
    }

    /** Called by the options sheet so new switches apply without restarting the trip. */
    private fun applySettings(target: FaceAnalyzer? = analyzer) {
        target?.sunglassesMode = settings.sunglassesMode
        target?.detectYawn = settings.detectYawn
        target?.earThreshold = profile.earThreshold
        motion.watchHarshMoves = settings.detectHarshDriving
        if (!DriveSession.isRunning.value) return
        if (settings.useGps && hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            speedTracker.start()
        } else {
            speedTracker.stop()
            updateSpeed(0f, GpsState.OFF)
        }
    }

    private val monitoringActive: Boolean
        get() = !settings.useGps || DriveSession.gpsState.value == GpsState.OFF || speedKmh > START_SPEED_KMH

    private fun onReading(reading: FaceReading) {
        if (!DriveSession.isRunning.value) return
        DriveSession.setFace(if (settings.showFaceMesh) reading.result else null)
        recorder.setMonitoring(monitoringActive)
        if (!monitoringActive) {
            clearProblem()
            DriveSession.setStatus(DriverStatus.WAITING_SPEED, 0)
            player.setLevel(0, R.string.voice_drowsy)
            return
        }
        val now = SystemClock.elapsedRealtime()
        checkConditions(reading, now)
        if (reading.yawnStarted) onYawn(now)
        updateProblem(reading, now)

        val level = alertLevel(now)
        val status = problem ?: if (now - lastYawnAt < YAWN_SHOWN_MS) DriverStatus.YAWNING else DriverStatus.AWAKE
        if (level == 2 && DriveSession.alertLevel.value < 2) countLevelTwo(now)
        DriveSession.setStatus(status, level)
        player.setLevel(level, voiceFor(status))
    }

    private fun updateProblem(reading: FaceReading, now: Long) {
        val current = when {
            reading.eyesClosedTooLong -> DriverStatus.DROWSY
            reading.headTurnedTooLong -> DriverStatus.DISTRACTED
            reading.faceLostTooLong -> DriverStatus.NO_FACE
            else -> null
        }
        if (current != null) {
            if (problem == null) problemSince = now
            if (problem != DriverStatus.DROWSY || current == DriverStatus.DROWSY) problem = current
            normalSince = 0L
            if (current != DriverStatus.NO_FACE && recordedThisEpisode.add(current)) recordAlert(current)
            return
        }
        if (problem == null) return
        // The alert ends by itself after the driver looks normal for a few seconds,
        // so nobody has to touch the phone to silence it.
        if (reading.faceFound && reading.eyesOpen) {
            if (normalSince == 0L) normalSince = now
            if (now - normalSince >= AWAKE_AGAIN_MS) clearProblem()
        } else {
            normalSince = 0L
        }
    }

    private fun clearProblem() {
        problem = null
        problemSince = 0L
        normalSince = 0L
        recordedThisEpisode.clear()
    }

    private fun alertLevel(now: Long): Int = when (problem) {
        null -> 0
        DriverStatus.DROWSY -> 2
        else -> if (now - problemSince >= ESCALATE_AFTER_MS) 2 else 1
    }

    @StringRes
    private fun voiceFor(status: DriverStatus): Int = when (status) {
        DriverStatus.DISTRACTED -> R.string.voice_look_ahead
        DriverStatus.NO_FACE -> R.string.voice_no_face
        else -> R.string.voice_drowsy
    }

    private fun countLevelTwo(now: Long) {
        levelTwoTimes.addLast(now)
        while (levelTwoTimes.isNotEmpty() && now - levelTwoTimes.first() > REPEAT_WINDOW_MS) levelTwoTimes.removeFirst()
        if (levelTwoTimes.size >= 3) {
            levelTwoTimes.clear()
            suggestRestStop()
        }
    }

    private fun onYawn(now: Long) {
        lastYawnAt = now
        recordEvent(DriverStats(userId = userId, yawnCount = 1))
        player.cue(R.string.voice_yawn)
        if (recorder.trip.yawnCount > 0 && recorder.trip.yawnCount % 3 == 0) suggestRestStop()
    }

    private fun checkConditions(reading: FaceReading, now: Long) {
        faceMissingSince = if (reading.faceFound) 0L else if (faceMissingSince == 0L) now else faceMissingSince
        val notice = when {
            reading.tooDark -> DriveNotice.LOW_LIGHT
            faceMissingSince > 0L && now - faceMissingSince > FACE_MISSING_HINT_MS -> DriveNotice.ADJUST_PHONE
            else -> null
        }
        val shown = DriveSession.notice.value
        if (notice != null && shown == null) {
            DriveSession.showNotice(notice)
            player.announce(getString(notice.message))
        } else if (notice == null && (shown == DriveNotice.LOW_LIGHT || shown == DriveNotice.ADJUST_PHONE)) {
            DriveSession.showNotice(null)
        }
    }

    private fun suggestRestStop() {
        DriveSession.showNotice(DriveNotice.TAKE_A_BREAK)
        player.announce(getString(R.string.voice_take_break), then = { voice.listen() })
    }

    private fun recordAlert(status: DriverStatus) {
        val frame = analyzer?.lastFrame
        val rotation = analyzer?.lastFrameRotation ?: 0
        val event = DriverStats(
            userId = userId,
            drowsyCount = if (status == DriverStatus.DROWSY) 1 else 0,
            headDistractedCount = if (status == DriverStatus.DISTRACTED) 1 else 0
        )
        recordEvent(event, frame, rotation)
    }

    private fun recordEvent(base: DriverStats, frame: android.graphics.Bitmap? = null, rotation: Int = 0) {
        if (userId.isEmpty()) return
        val location = speedTracker.freshLocation()
        val event = base.copy(
            timestamp = System.currentTimeMillis(),
            speed = speedKmh,
            latitude = location?.latitude,
            longitude = location?.longitude,
            tripId = recorder.trip.id
        )
        recorder.addEvent(event)
        DriveSession.setCounters(recorder.counters)
        lifecycleScope.launch(Dispatchers.IO) {
            val photoPath = frame?.let { EventPhoto.save(this@DriveService, it, rotation, event.timestamp) }.orEmpty()
            repository.saveStats(event.copy(localImagePath = photoPath))
            SyncWorker.scheduleImmediate(this@DriveService)
        }
    }

    private fun onLocation(kmh: Float, state: GpsState, location: Location?) {
        previousSpeedKmh = speedKmh
        updateSpeed(kmh, state)
        if (location != null) {
            recorder.addLocation(location, kmh)
            checkHotspot(location)
        }
        val now = SystemClock.elapsedRealtime()
        checkLongDrive(now)
        checkAutoEnd(kmh, state, now)
        if (now - lastSaveAt > SAVE_EVERY_MS) {
            lastSaveAt = now
            DriveSession.setCounters(recorder.counters)
            lifecycleScope.launch { recorder.save(System.currentTimeMillis()) }
        }
    }

    private fun updateSpeed(kmh: Float, state: GpsState) {
        speedKmh = kmh
        if (state == GpsState.OK) hadGpsFix = true
        // Losing the signal after a fix (a tunnel) keeps the car counted as moving, because
        // the speed is unknown. Before the first fix, e.g. indoors, the car counts as stopped.
        val moving = when (state) {
            GpsState.OFF -> false
            GpsState.OK -> kmh >= MOVING_KMH
            GpsState.SEARCHING, GpsState.WEAK -> hadGpsFix
        }
        DriveSession.setSpeed(kmh, state, moving)
    }

    private fun checkHotspot(location: Location) {
        val spot = hotspots?.hotspotAhead(location) ?: return
        DriveSession.showNotice(DriveNotice.HOTSPOT_AHEAD)
        player.announce(getString(R.string.voice_hotspot, spot.events))
    }

    private fun checkLongDrive(now: Long) {
        if (now < nextBreakReminderAt) return
        nextBreakReminderAt = now + BREAK_EVERY_MS
        DriveSession.showNotice(DriveNotice.LONG_DRIVE)
        player.announce(getString(R.string.voice_long_drive), then = { voice.listen() })
    }

    private fun checkAutoEnd(kmh: Float, state: GpsState, now: Long) {
        if (state != GpsState.OK || kmh >= MOVING_KMH) {
            stoppedSince = 0L
            return
        }
        if (stoppedSince == 0L) stoppedSince = now
        if (now - stoppedSince >= AUTO_END_MS && recorder.trip.distanceMeters > 0) {
            player.announce(getString(R.string.voice_trip_auto_end))
            stopSelf()
        }
    }

    private fun onHarshMove() {
        if (settings.useGps && speedKmh < HARSH_MIN_SPEED_KMH) return
        val braking = speedKmh < previousSpeedKmh
        recorder.addHarshMove(braking)
        recordEvent(DriverStats(userId = userId, harshCount = 1))
        player.cue(if (braking) R.string.voice_harsh_brake else R.string.voice_harsh_accel)
    }

    private fun onVoiceCommand(command: VoiceCommands.Command) {
        when (command) {
            VoiceCommands.Command.I_AM_AWAKE -> {
                player.quietForAWhile()
                player.announce(getString(R.string.voice_ok_noted))
            }
            VoiceCommands.Command.FIND_REST_STOP -> {
                DriveSession.requestRestStop(true)
                player.announce(getString(R.string.voice_rest_stop_when_stopped))
            }
            VoiceCommands.Command.CANCEL -> if (crashTimer != null) cancelCrash()
        }
    }

    private fun startCrashCountdown() {
        if (crashTimer != null) return
        DriveSession.setCrashCountdown(CRASH_COUNTDOWN_S)
        player.announce(getString(R.string.voice_crash), urgent = true, then = { voice.listen() })
        showCrashScreen()
        crashTimer = object : CountDownTimer(CRASH_COUNTDOWN_S * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                DriveSession.setCrashCountdown(((millisUntilFinished + 999) / 1000).toInt())
                player.beepOnce()
            }

            override fun onFinish() = sendCrashAlert()
        }.start()
    }

    private fun cancelCrash() {
        if (crashTimer == null) return
        stopCrashCountdown()
        player.announce(getString(R.string.voice_crash_cancelled), urgent = true)
    }

    private fun sendCrashAlert() {
        if (crashTimer == null) return
        stopCrashCountdown()
        val location = speedTracker.freshLocation()
        CrashAlertWorker.send(this, location?.latitude, location?.longitude)
        player.announce(getString(R.string.voice_crash_sent), urgent = true)
    }

    private fun stopCrashCountdown() {
        crashTimer?.cancel()
        crashTimer = null
        DriveSession.setCrashCountdown(null)
        NotificationManagerCompat.from(this).cancel(Notifications.CRASH_ID)
    }

    // Android may block opening a screen from the background, so the countdown also
    // comes as a full-screen notification; the countdown itself runs here either way.
    private fun showCrashScreen() {
        val screen = Intent(this, CrashCountdownActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val open = PendingIntent.getActivity(this, 1, screen, PendingIntent.FLAG_IMMUTABLE)
        runCatching { startActivity(screen) }
        if (!hasPermission(Manifest.permission.POST_NOTIFICATIONS)) return
        val notification = NotificationCompat.Builder(this, Notifications.ALERT_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_driveguard)
            .setContentTitle(getString(R.string.crash_title))
            .setContentText(getString(R.string.crash_countdown_notice))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setFullScreenIntent(open, true)
            .addAction(0, getString(R.string.crash_i_am_ok), actionIntent(ACTION_CANCEL_CRASH, 2))
            .addAction(0, getString(R.string.crash_send_now), actionIntent(ACTION_SEND_CRASH_NOW, 3))
            .build()
        NotificationManagerCompat.from(this).notify(Notifications.CRASH_ID, notification)
    }

    private fun actionIntent(action: String, code: Int): PendingIntent =
        PendingIntent.getService(this, code, Intent(this, DriveService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)

    private fun driveNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, HomeActivity::class.java).putExtra(HomeActivity.EXTRA_OPEN_DRIVE, true),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, Notifications.DRIVE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_driveguard)
            .setContentTitle(getString(R.string.drive_notification_title))
            .setContentText(getString(R.string.drive_notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun foregroundTypes(): Int {
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        if (settings.useGps && hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (hasPermission(Manifest.permission.RECORD_AUDIO)) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        return types
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val ACTION_STOP = "stop"
        private const val ACTION_CANCEL_CRASH = "cancel_crash"
        private const val ACTION_SEND_CRASH_NOW = "send_crash_now"
        private const val ACTION_APPLY_SETTINGS = "apply_settings"

        private const val START_SPEED_KMH = 20f
        private const val MOVING_KMH = 5f
        private const val HARSH_MIN_SPEED_KMH = 10f
        private const val CRASH_COUNTDOWN_S = 15
        private const val AWAKE_AGAIN_MS = 3_000L
        private const val ESCALATE_AFTER_MS = 3_000L
        private const val YAWN_SHOWN_MS = 2_000L
        private const val REPEAT_WINDOW_MS = 5 * 60_000L
        private const val FACE_MISSING_HINT_MS = 10_000L
        private const val BREAK_EVERY_MS = 2 * 60 * 60_000L
        private const val AUTO_END_MS = 5 * 60_000L
        private const val SAVE_EVERY_MS = 30_000L

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, DriveService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, DriveService::class.java).setAction(ACTION_STOP))
        }

        fun cancelCrash(context: Context) {
            context.startService(Intent(context, DriveService::class.java).setAction(ACTION_CANCEL_CRASH))
        }

        fun sendCrashNow(context: Context) {
            context.startService(Intent(context, DriveService::class.java).setAction(ACTION_SEND_CRASH_NOW))
        }

        fun applySettings(context: Context) {
            if (!DriveSession.isRunning.value) return
            context.startService(Intent(context, DriveService::class.java).setAction(ACTION_APPLY_SETTINGS))
        }
    }
}
