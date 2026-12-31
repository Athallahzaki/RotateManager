package com.zaki.rotationapp

import android.content.Context

/**
 * Central dispatcher for rotation control.
 * Priority: Shizuku (no permissions needed by user) → WRITE_SETTINGS (user-grantable).
 * All rotation operations in the app should route through here.
 */
object RotationController {

    enum class Method(val label: String) {
        SHIZUKU("Shizuku"),
        WRITE_SETTINGS("System Settings"),
        NONE("None")
    }

    /** Returns whichever method is currently available, in priority order. */
    fun getActiveMethod(context: Context): Method {
        return when {
            ShizukuHelper.hasPermission() -> Method.SHIZUKU
            SettingsHelper.canWriteSettings(context) -> Method.WRITE_SETTINGS
            else -> Method.NONE
        }
    }

    /** True if at least one control method is available. */
    fun isAnyMethodAvailable(context: Context): Boolean {
        return getActiveMethod(context) != Method.NONE
    }

    /**
     * Applies a fixed/sensor rotation mode using whichever backend is available.
     * Sensor-based modes must still be started via RotationService separately.
     */
    fun applyRotationMode(context: Context, mode: RotationMode) {
        when (getActiveMethod(context)) {
            Method.SHIZUKU -> ShizukuHelper.setRotationMode(mode)
            Method.WRITE_SETTINGS -> SettingsHelper.setRotationMode(context, mode)
            Method.NONE -> {} // No-op — caller should guard with isAnyMethodAvailable()
        }
    }

    /**
     * Locks rotation to a specific surface rotation value (0–3).
     * Used by RotationService's OrientationEventListener for sensor-based modes.
     */
    fun applyRotationLock(context: Context, rotation: Int) {
        when (getActiveMethod(context)) {
            Method.SHIZUKU -> ShizukuHelper.runCommand("cmd", "window", "user-rotation", "lock", "$rotation")
            Method.WRITE_SETTINGS -> SettingsHelper.applyRotationLock(context, rotation)
            Method.NONE -> {}
        }
    }
}
