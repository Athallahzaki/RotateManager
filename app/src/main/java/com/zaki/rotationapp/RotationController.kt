package com.zaki.rotationapp

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import java.util.concurrent.Executors

/**
 * Central dispatcher for rotation control.
 * Priority: Shizuku -> WRITE_SETTINGS (with automatic fallback if Shizuku command fails).
 */
object RotationController {

    private val commandExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "RotationCommandWorker").apply { isDaemon = true }
    }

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
     * Unified entry point to persist and apply a rotation mode from any UI or receiver.
     * Returns false if no rotation control method is currently authorized.
     */
    fun selectMode(context: Context, mode: RotationMode): Boolean {
        if (!isAnyMethodAvailable(context)) return false
        val appContext = context.applicationContext
        PreferencesHelper.saveRotationMode(appContext, mode)
        if (mode.isSensorBased) {
            RotationService.start(appContext, mode)
        } else {
            RotationService.stop(appContext)
            applyRotationMode(appContext, mode)
        }
        requestTileRefresh(appContext)
        return true
    }

    /**
     * Applies a fixed rotation mode asynchronously using whichever backend is available.
     * Falls back to WRITE_SETTINGS if Shizuku fails.
     */
    fun applyRotationMode(context: Context, mode: RotationMode) {
        val appContext = context.applicationContext
        when (getActiveMethod(appContext)) {
            Method.SHIZUKU -> commandExecutor.execute {
                val success = ShizukuHelper.setRotationMode(mode)
                if (!success && SettingsHelper.canWriteSettings(appContext)) {
                    SettingsHelper.setRotationMode(appContext, mode)
                }
            }
            Method.WRITE_SETTINGS -> SettingsHelper.setRotationMode(appContext, mode)
            Method.NONE -> {}
        }
    }

    /**
     * Locks rotation to a specific surface rotation value (0-3).
     * Used by RotationService's OrientationEventListener for sensor-based modes.
     */
    fun applyRotationLock(context: Context, rotation: Int) {
        val appContext = context.applicationContext
        when (getActiveMethod(appContext)) {
            Method.SHIZUKU -> commandExecutor.execute {
                val success = ShizukuHelper.applyRotationLock(rotation)
                if (!success && SettingsHelper.canWriteSettings(appContext)) {
                    SettingsHelper.applyRotationLock(appContext, rotation)
                }
            }
            Method.WRITE_SETTINGS -> SettingsHelper.applyRotationLock(appContext, rotation)
            Method.NONE -> {}
        }
    }

    fun requestTileRefresh(context: Context) {
        try {
            TileService.requestListeningState(
                context,
                ComponentName(context, RotationTileService::class.java)
            )
        } catch (_: Exception) {}
    }
}
