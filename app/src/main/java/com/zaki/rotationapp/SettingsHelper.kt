package com.zaki.rotationapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

object SettingsHelper {

    /**
     * Returns true if the user has granted "Modify system settings" (WRITE_SETTINGS)
     * to this app.
     */
    fun canWriteSettings(context: Context): Boolean {
        return Settings.System.canWrite(context)
    }

    /**
     * Applies a fixed rotation mode by writing directly to Settings.System.
     * Sensor modes are handled externally by RotationService.
     */
    fun setRotationMode(context: Context, mode: RotationMode): Boolean {
        if (!canWriteSettings(context)) return false
        return try {
            when {
                mode == RotationMode.AUTO -> {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        1
                    )
                }
                mode.surfaceRotation != null -> applyLock(context, mode.surfaceRotation)
                else -> true
            }
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Locks rotation to a specific surface rotation value (0-3).
     * Called by RotationService's sensor listener for dynamic modes.
     */
    fun applyRotationLock(context: Context, rotation: Int): Boolean {
        if (!canWriteSettings(context)) return false
        return try {
            applyLock(context, rotation)
        } catch (_: SecurityException) {
            false
        }
    }

    private fun applyLock(context: Context, rotation: Int): Boolean {
        val disabledAuto = Settings.System.putInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            0
        )
        val setRotation = Settings.System.putInt(
            context.contentResolver,
            Settings.System.USER_ROTATION,
            rotation
        )
        return disabledAuto && setRotation
    }

    /**
     * Opens the "Modify system settings" permission page for this app.
     */
    fun openWriteSettingsScreen(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            // Fallback to general settings if the specific screen is unavailable
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
