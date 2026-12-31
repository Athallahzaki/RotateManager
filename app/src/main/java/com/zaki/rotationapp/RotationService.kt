package com.zaki.rotationapp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.view.OrientationEventListener
import androidx.core.app.NotificationCompat

class RotationService : Service() {

    private var orientationListener: OrientationEventListener? = null
    private var currentMode: RotationMode = RotationMode.AUTO
    private var lastSettledRotation = -1
    private var isReceiverRegistered = false

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON  -> orientationListener?.enable()
                Intent.ACTION_SCREEN_OFF -> orientationListener?.disable()
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "rotation_service_channel"
        private const val NOTIFICATION_ID = 101
        const val EXTRA_MODE = "extra_mode"

        fun start(context: Context, mode: RotationMode) {
            val intent = Intent(context, RotationService::class.java).apply {
                putExtra(EXTRA_MODE, mode.id)
            }
            // minSdk 26 — startForegroundService is always safe
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RotationService::class.java))
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(screenStateReceiver, filter)
        isReceiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val modeId = intent?.getIntExtra(EXTRA_MODE, RotationMode.AUTO.id) ?: RotationMode.AUTO.id
        val mode = RotationMode.fromId(modeId)

        if (mode != currentMode) {
            currentMode = mode
            setupOrientationListener()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, createNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, createNotification())
        }
        return START_STICKY
    }

    private fun setupOrientationListener() {
        orientationListener?.disable()

        // Static modes: delegate to the active backend once, then stop
        if (currentMode !in setOf(RotationMode.SENSOR_PORTRAIT, RotationMode.SENSOR_LANDSCAPE, RotationMode.FULL_SENSOR)) {
            RotationController.applyRotationMode(this, currentMode)
            stopSelf()
            return
        }

        // Sensor modes: lock to a sane initial orientation, then track device movement
        val initialRotation = when (currentMode) {
            RotationMode.SENSOR_PORTRAIT  -> 0
            RotationMode.SENSOR_LANDSCAPE -> 1
            else                          -> 0 // FULL_SENSOR defaults to portrait
        }
        lastSettledRotation = initialRotation
        RotationController.applyRotationLock(this, initialRotation)

        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val target = resolveTargetRotation(orientation) ?: return
                if (target != lastSettledRotation) {
                    lastSettledRotation = target
                    RotationController.applyRotationLock(this@RotationService, target)
                }
            }
        }
        orientationListener?.enable()
    }

    /**
     * Maps a raw device orientation angle (0–359°) to a surface rotation constant (0–3),
     * filtered by the current sensor mode. Returns null if the orientation is ambiguous
     * (i.e. the current axis should stay locked).
     */
    private fun resolveTargetRotation(orientation: Int): Int? = when (currentMode) {
        RotationMode.SENSOR_PORTRAIT -> when {
            orientation in 315..359 || orientation in 0..45  -> 0  // upright portrait
            orientation in 135..225                          -> 2  // reverse portrait
            else                                             -> null
        }
        RotationMode.SENSOR_LANDSCAPE -> when {
            orientation in 45..135  -> 3  // landscape (rotated left)
            orientation in 225..315 -> 1  // reverse landscape (rotated right)
            else                    -> null
        }
        RotationMode.FULL_SENSOR -> when {
            orientation in 315..359 || orientation in 0..45 -> 0
            orientation in 45..135                          -> 3
            orientation in 135..225                         -> 2
            else                                            -> 1
        }
        else -> null
    }

    private fun createNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Orientation Lock Active")
            .setContentText("Mode: ${currentMode.label}")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

    private fun createNotificationChannel() {
        // minSdk 26 — NotificationChannel is always available
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Rotation Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Service for managing custom rotation modes" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        orientationListener?.disable()
        if (isReceiverRegistered) {
            try { unregisterReceiver(screenStateReceiver) } catch (_: Exception) {}
            isReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
