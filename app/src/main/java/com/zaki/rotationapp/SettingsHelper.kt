package com.zaki.rotationapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object SettingsHelper {

    /**
     * Returns true if the user has granted "Modify system settings" (WRITE_SETTINGS)
     * to this app. Requires WRITE_SETTINGS declared in the manifest.
     */
    fun canWriteSettings(context: Context): Boolean {
        return Settings.System.canWrite(context)
    }

    /**
     * Applies a fixed rotation mode by writing directly to Settings.System.
     * Requires canWriteSettings() == true.
     * Sensor modes are handled externally by RotationService.
     */
    fun setRotationMode(context: Context, mode: RotationMode) {
        when (mode) {
            RotationMode.AUTO -> {
                // Turn on auto-rotate (accelerometer free)
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    1
                )
            }
            RotationMode.PORTRAIT -> applyLock(context, 0)
            RotationMode.LANDSCAPE -> applyLock(context, 1)
            RotationMode.REVERSE_PORTRAIT -> applyLock(context, 2)
            RotationMode.REVERSE_LANDSCAPE -> applyLock(context, 3)
            // Sensor modes (SENSOR_PORTRAIT, SENSOR_LANDSCAPE, FULL_SENSOR) are
            // handled by RotationService's OrientationEventListener calling applyRotationLock()
            else -> {}
        }
    }

    /**
     * Locks rotation to a specific surface rotation value (0–3).
     * Called repeatedly by RotationService's sensor listener for dynamic modes.
     */
    fun applyRotationLock(context: Context, rotation: Int) {
        applyLock(context, rotation)
    }

    private fun applyLock(context: Context, rotation: Int) {
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            0
        )
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.USER_ROTATION,
            rotation
        )
    }

    /**
     * Opens the "Modify system settings" permission page for this app.
     */
    fun openWriteSettingsScreen(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
