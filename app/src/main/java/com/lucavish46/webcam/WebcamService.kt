package com.lucavish46.webcam

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.SensorManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.view.OrientationEventListener
import android.view.Surface
import android.view.SurfaceView
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.sources.video.Camera2Source
import com.pedro.rtspserver.RtspServerStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

class WebcamService : Service(), ConnectChecker {

    interface StatusListener {
        fun onStatusChanged(status: String)
    }

    private val binder = LocalBinder()
    private var stream: RtspServerStream? = null
    private var orientationListener: OrientationEventListener? = null
    private var lastRotation = -1
    var statusListener: StatusListener? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_STREAM -> if (!isRunning) startStream()
            ACTION_STOP_STREAM -> if (isRunning) stopStream()
        }
        return START_NOT_STICKY
    }

    inner class LocalBinder : Binder() {
        val service: WebcamService get() = this@WebcamService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createChannel()
        stream = RtspServerStream(this, PORT, this).apply {
            getGlInterface().autoHandleOrientation = false
            prepareVideo(VIDEO_WIDTH, VIDEO_HEIGHT, VIDEO_BITRATE, rotation = 0)
            prepareAudio(AUDIO_SAMPLE_RATE, true, AUDIO_BITRATE)
        }
        applyRotation(currentDisplayRotation())
        orientationListener =
            object : OrientationEventListener(this, SensorManager.SENSOR_DELAY_NORMAL) {
                override fun onOrientationChanged(degrees: Int) {
                    if (degrees == ORIENTATION_UNKNOWN) return
                    val rotation = ((degrees + 45) / 90 % 4) * 90
                    if (rotation == lastRotation) return
                    lastRotation = rotation
                    applyRotation(rotation)
                }
            }.also { it.enable() }
    }

    val isStreaming: Boolean get() = stream?.isStreaming == true

    fun startStream() {
        val s = stream ?: return
        startForegroundCompat()
        isRunning = true
        s.startStream()
    }

    fun stopStream() {
        stream?.stopStream()
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        updateStatus("Stopped")
    }

    fun rtspUrls(): List<String> {
        val urls = localIps().map { "rtsp://$it:$PORT/" }
        return urls + "rtsp://127.0.0.1:$PORT/  (USB)"
    }

    fun startPreview(surfaceView: SurfaceView) {
        val s = stream ?: return
        if (!s.isOnPreview) s.startPreview(surfaceView)
    }

    fun stopPreview() {
        val s = stream ?: return
        if (s.isOnPreview) s.stopPreview()
    }

    fun setPreviewResolution(width: Int, height: Int) {
        val s = stream ?: return
        try {
            s.getGlInterface().setPreviewResolution(width, height)
        } catch (_: IllegalStateException) {
        }
    }

    fun switchCamera() {
        val source = stream?.videoSource
        if (source is Camera2Source) source.switchCamera()
    }

    override fun onDestroy() {
        super.onDestroy()
        orientationListener?.disable()
        orientationListener = null
        isRunning = false
        stream?.let {
            if (it.isStreaming) it.stopStream()
            it.release()
        }
        stream = null
    }

    private fun applyRotation(rotation: Int) {
        val gl = stream?.getGlInterface() ?: return
        gl.setCameraOrientation(if (rotation == 0) 270 else rotation - 90)
        gl.setIsPortrait(rotation == 0 || rotation == 180)
    }

    private fun currentDisplayRotation(): Int =
        when (getSystemService(WindowManager::class.java).defaultDisplay.rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }

    override fun onConnectionStarted(url: String) {
        updateStatus("Waiting for a client…")
    }

    override fun onConnectionSuccess() {
        updateStatus("Streaming")
    }

    override fun onConnectionFailed(reason: String) {
        updateStatus("Failed: $reason")
    }

    override fun onNewBitrate(bitrate: Long) {
        updateStatus(String.format(Locale.US, "Streaming — %.1f Mb/s", bitrate / 1_000_000f))
    }

    override fun onDisconnect() {
        updateStatus("Client left — still waiting on rtsp://" + (localIps().firstOrNull() ?: "") + ":$PORT/")
    }

    override fun onAuthError() {
        updateStatus("Authentication error")
    }

    override fun onAuthSuccess() {
    }

    private fun localIps(): List<String> {
        val result = mutableListOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                for (address in ni.inetAddresses) {
                    if (address is Inet4Address && !address.isLoopbackAddress) {
                        address.hostAddress?.let { if (it !in result) result.add(it) }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun updateStatus(status: String) {
        statusListener?.onStatusChanged(status)
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val ip = localIps().firstOrNull()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.camera_in_use))
            .setContentText(if (ip != null) "rtsp://$ip:$PORT/" else "rtsp://127.0.0.1:$PORT/ (USB)")
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Webcam", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val PORT = 8554
        const val ACTION_START_STREAM = "com.lucavish46.webcam.START_STREAM"
        const val ACTION_STOP_STREAM = "com.lucavish46.webcam.STOP_STREAM"

        @Volatile
        var isRunning = false
            private set

        private const val CHANNEL_ID = "webcam"
        private const val NOTIFICATION_ID = 1
        private const val VIDEO_WIDTH = 1280
        private const val VIDEO_HEIGHT = 720
        private const val VIDEO_BITRATE = 2_500_000
        private const val AUDIO_SAMPLE_RATE = 44100
        private const val AUDIO_BITRATE = 128_000
    }
}
