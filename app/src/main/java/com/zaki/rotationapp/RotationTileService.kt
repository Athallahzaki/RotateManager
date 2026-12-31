package com.zaki.rotationapp

import android.app.AlertDialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.OrientationEventListener
import android.view.Surface
import android.view.WindowManager

class RotationTileService : TileService() {

    private var orientationListener: OrientationEventListener? = null
    private var lastObservedOrientation: Int = OrientationEventListener.ORIENTATION_UNKNOWN

    override fun onCreate() {
        super.onCreate()
        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation != ORIENTATION_UNKNOWN) {
                    lastObservedOrientation = orientation
                }
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
        orientationListener?.enable()
    }

    override fun onStopListening() {
        super.onStopListening()
        orientationListener?.disable()
    }

    override fun onDestroy() {
        orientationListener?.disable()
        orientationListener = null
        super.onDestroy()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val currentMode = PreferencesHelper.getRotationMode(this)
        tile.label = currentMode.label
        tile.icon = Icon.createWithResource(this, currentMode.iconRes)
        tile.state = if (currentMode == RotationMode.AUTO) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!RotationController.isAnyMethodAvailable(this)) {
            showPermissionRequiredDialog()
            return
        }

        val currentMode = PreferencesHelper.getRotationMode(this)
        val physicalMode = getCurrentPhysicalRotationMode()

        val newMode = if (currentMode == physicalMode) {
            RotationMode.AUTO
        } else {
            physicalMode
        }
        RotationController.selectMode(this, newMode)
        updateTileState()
    }

    private fun getCurrentPhysicalRotationMode(): RotationMode {
        val orientation = lastObservedOrientation
        if (orientation != OrientationEventListener.ORIENTATION_UNKNOWN) {
            return when {
                orientation >= 315 || orientation < 45 -> RotationMode.PORTRAIT
                orientation in 45..134                 -> RotationMode.REVERSE_LANDSCAPE
                orientation in 135..224                -> RotationMode.REVERSE_PORTRAIT
                else                                   -> RotationMode.LANDSCAPE
            }
        }

        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        @Suppress("DEPRECATION")
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay

        return when (display?.rotation ?: Surface.ROTATION_0) {
            Surface.ROTATION_90  -> RotationMode.LANDSCAPE
            Surface.ROTATION_180 -> RotationMode.REVERSE_PORTRAIT
            Surface.ROTATION_270 -> RotationMode.REVERSE_LANDSCAPE
            else                 -> RotationMode.PORTRAIT
        }
    }

    private fun showPermissionRequiredDialog() {
        val dialog = AlertDialog.Builder(
            ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_DayNight)
        )
            .setTitle("Permission Required")
            .setMessage(
                "No rotation method is active.\n\n" +
                "• Grant Shizuku permission, or\n" +
                "• Enable 'Modify system settings' in the app."
            )
            .setPositiveButton("Open App") { d, _ -> d.dismiss(); openMainActivity() }
            .setNegativeButton("Cancel") { d, _ -> d.dismiss() }
            .create()
        showDialog(dialog)
    }

    private fun openMainActivity() {
        val intent = (packageManager.getLaunchIntentForPackage(packageName) ?: return)
            .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
