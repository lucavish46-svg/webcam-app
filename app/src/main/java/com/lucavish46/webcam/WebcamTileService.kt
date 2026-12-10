package com.lucavish46.webcam

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.content.Intent
import android.app.PendingIntent
import android.os.Build

class WebcamTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!hasMediaPermissions()) {
            openApp()
            return
        }
        if (WebcamService.isRunning) {
            startService(
                Intent(this, WebcamService::class.java)
                    .setAction(WebcamService.ACTION_STOP_STREAM)
            )
            updateTile()
        } else {
            try {
                startForegroundService(
                    Intent(this, WebcamService::class.java)
                        .setAction(WebcamService.ACTION_START_STREAM)
                )
                updateTile()
            } catch (_: Exception) {
                openApp()
            }
        }
    }

    private fun hasMediaPermissions(): Boolean =
        checkSelfPermission(android.Manifest.permission.CAMERA) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (WebcamService.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (WebcamService.isRunning) {
            getString(R.string.tile_active)
        } else {
            getString(R.string.tile_idle)
        }
        tile.updateTile()
    }
}
