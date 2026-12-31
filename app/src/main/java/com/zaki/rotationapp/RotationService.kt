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
import androidx.core.content.ContextCompat

class RotationService : Service() {

    private var orientationListener: OrientationEventListener? = null
    private var currentMode: RotationMode? = null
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

        fun start(context: Context, mode: RotationMode): Boolean {
            val intent = Intent(context, RotationService::class.java).apply {
                putExtra(EXTRA_MODE, mode.id)
            }
            return try {
                context.startForegroundService(intent)
                true
            } catch (_: Exception) {
                // Can occur on Android 12+/14+ when started from restricted background states
                false
            }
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
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isReceiverRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Restore persisted mode when restarted by START_STICKY with a null intent
        val mode = if (intent != null && intent.hasExtra(EXTRA_MODE)) {
            RotationMode.fromId(intent.getIntExtra(EXTRA_MODE, RotationMode.AUTO.id))
        } else {
            PreferencesHelper.getRotationMode(this)
        }

        // Always promote to foreground promptly to satisfy startForegroundService contract
        startForegroundCompat(mode)

        if (!mode.isSensorBased || !RotationController.isAnyMethodAvailable(this)) {
            if (!mode.isSensorBased && RotationController.isAnyMethodAvailable(this)) {
                RotationController.applyRotationMode(this, mode)
            }
            stopSelf()
            return START_NOT_STICKY
        }

        if (mode != currentMode) {
            currentMode = mode
            setupOrientationListener(mode)
        }

        return START_STICKY
    }

    private fun startForegroundCompat(mode: RotationMode) {
        val notification = createNotification(mode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun setupOrientationListener(mode: RotationMode) {
        orientationListener?.disable()

        val initialRotation = when (mode) {
            RotationMode.SENSOR_PORTRAIT  -> 0
            RotationMode.SENSOR_LANDSCAPE -> 1
            else                          -> 0 // FULL_SENSOR defaults to portrait
        }
        lastSettledRotation = initialRotation
        RotationController.applyRotationLock(this, initialRotation)

        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val target = resolveTargetRotation(mode, orientation) ?: return
                if (target != lastSettledRotation) {
                    lastSettledRotation = target
                    RotationController.applyRotationLock(this@RotationService, target)
                }
            }
        }
        orientationListener?.enable()
    }

    /**
     * Maps a raw device orientation angle (0-359 degrees) to a surface rotation constant (0-3)
     * with a +/-30 degree acceptance cone around each cardinal angle (leaving a 30 degree
     * hysteresis dead zone around 45/135/225/315 degrees to prevent rapid flickering).
     */
    private fun resolveTargetRotation(mode: RotationMode, orientation: Int): Int? = when (mode) {
        RotationMode.SENSOR_PORTRAIT -> when {
            orientation >= 330 || orientation <= 30 -> 0 // upright portrait (ROTATION_0)
            orientation in 150..210                 -> 2 // reverse portrait (ROTATION_180)
            else                                    -> null
        }
        RotationMode.SENSOR_LANDSCAPE -> when {
            orientation in 60..120  -> 3 // reverse landscape, rotated clockwise (ROTATION_270)
            orientation in 240..300 -> 1 // landscape, rotated counter-clockwise (ROTATION_90)
            else                    -> null
        }
        RotationMode.FULL_SENSOR -> when {
            orientation >= 330 || orientation <= 30 -> 0
            orientation in 60..120                  -> 3
            orientation in 150..210                 -> 2
            orientation in 240..300                 -> 1
            else                                    -> null
        }
        else -> null
    }

    private fun createNotification(mode: RotationMode): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Orientation Lock Active")
            .setContentText("Mode: ${mode.label}")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

    private fun createNotificationChannel() {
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
