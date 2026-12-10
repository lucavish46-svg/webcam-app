package com.lucavish46.webcam

import android.Manifest
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity(), WebcamService.StatusListener {

    private lateinit var surfaceView: SurfaceView
    private lateinit var txtStatus: TextView
    private lateinit var txtUrls: TextView
    private lateinit var btnToggle: Button
    private lateinit var btnMode: Button
    private lateinit var btnSwitch: Button

    private var service: WebcamService? = null
    private var bound = false
    private var shouldAutoStart = false

    private val requiredPermissions: Array<String>
        get() = buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            val mediaGranted = result
                .filterKeys { it != Manifest.permission.POST_NOTIFICATIONS }
                .values.all { it }
            if (mediaGranted) {
                startAndBindService()
            } else {
                txtStatus.text = getString(R.string.permissions_needed)
            }
        }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val local = (binder as WebcamService.LocalBinder).service
            service = local
            local.statusListener = this@MainActivity
            bound = true
            if (surfaceView.holder.surface != null) local.startPreview(surfaceView)
            if (shouldAutoStart && !local.isStreaming && hasPermissions()) {
                shouldAutoStart = false
                local.startStream()
            }
            updateUi()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
            bound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shouldAutoStart = savedInstanceState == null
        setContentView(R.layout.activity_main)

        surfaceView = findViewById(R.id.surfaceView)
        txtStatus = findViewById(R.id.txt_status)
        txtUrls = findViewById(R.id.txt_urls)
        btnToggle = findViewById(R.id.btn_toggle)
        btnMode = findViewById(R.id.btn_mode)
        btnSwitch = findViewById(R.id.btn_switch)

        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                service?.startPreview(surfaceView)
            }

            override fun surfaceChanged(
                holder: SurfaceHolder, format: Int, width: Int, height: Int
            ) {
                service?.setPreviewResolution(width, height)
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                service?.stopPreview()
            }
        })

        btnToggle.setOnClickListener { toggleStream() }
        btnMode.setOnClickListener { promptModeChange() }
        btnSwitch.setOnClickListener { service?.switchCamera() }

        if (hasPermissions()) {
            startAndBindService()
        } else {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    override fun onStatusChanged(status: String) {
        runOnUiThread {
            txtStatus.text = status
            updateUi()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        service?.statusListener = null
        if (bound) unbindService(connection)
        val s = service
        if (s != null && !s.isStreaming) {
            stopService(Intent(this, WebcamService::class.java))
        }
        service = null
    }

    private fun toggleStream() {
        val s = service ?: return
        if (s.isStreaming) {
            s.stopStream()
        } else {
            if (!hasPermissions()) {
                permissionLauncher.launch(requiredPermissions)
                return
            }
            s.startStream()
        }
        updateUi()
    }

    private fun promptModeChange() {
        val s = service ?: return
        if (s.mode == StreamMode.SRT) {
            changeMode(StreamMode.RTSP)
            return
        }
        val input = EditText(this).apply {
            hint = getString(R.string.srt_host_hint)
            setText(s.srtHost)
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.srt_dialog_title))
            .setMessage(getString(R.string.srt_dialog_message))
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val host = input.text.toString().trim()
                if (host.isNotEmpty()) changeMode(StreamMode.SRT, host)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun changeMode(next: StreamMode, host: String = "") {
        val s = service ?: return
        val wasStreaming = s.isStreaming
        if (wasStreaming) s.stopStream()
        s.stopPreview()
        if (!s.switchMode(next, host)) return
        if (surfaceView.holder.surface != null) s.startPreview(surfaceView)
        if (wasStreaming && hasPermissions()) s.startStream()
        updateUi()
    }

    private fun updateUi() {
        val s = service ?: return
        val streaming = s.isStreaming
        btnToggle.text = getString(if (streaming) R.string.btn_stop else R.string.btn_start)
        btnMode.text = getString(
            if (s.mode == StreamMode.SRT) R.string.btn_mode_srt else R.string.btn_mode_rtsp
        )
        txtUrls.text = s.displayUrls().joinToString("\n")
    }

    private fun hasPermissions(): Boolean = requiredPermissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun startAndBindService() {
        startService(Intent(this, WebcamService::class.java))
        if (!bound) {
            bindService(
                Intent(this, WebcamService::class.java), connection, Context.BIND_AUTO_CREATE
            )
        }
    }
}
