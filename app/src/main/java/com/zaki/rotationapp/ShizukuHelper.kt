package com.zaki.rotationapp

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.lang.reflect.Method
import java.util.concurrent.TimeUnit

object ShizukuHelper {

    private const val COMMAND_TIMEOUT_SECONDS = 3L

    @Suppress("DiscouragedPrivateApi")
    private val newProcessMethod: Method? by lazy {
        try {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
        } catch (_: Throwable) {
            null
        }
    }

    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun hasPermission(): Boolean {
        if (!isShizukuAvailable()) return false
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Executes a command via Shizuku's newProcess (accessed via reflection).
     * Must be called from a background thread to avoid blocking the UI thread.
     */
    fun runCommand(vararg args: String): Boolean {
        if (!hasPermission()) return false
        val method = newProcessMethod ?: return false
        var process: Process? = null
        return try {
            val cmdArray: Array<String> = arrayOf(*args)
            process = method.invoke(null, cmdArray, null, null) as? Process ?: return false

            val finished = process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                false
            } else {
                process.exitValue() == 0
            }
        } catch (_: Throwable) {
            false
        } finally {
            try { process?.inputStream?.close() } catch (_: Throwable) {}
            try { process?.errorStream?.close() } catch (_: Throwable) {}
            try { process?.outputStream?.close() } catch (_: Throwable) {}
            process?.destroy()
        }
    }

    /**
     * Applies a fixed rotation mode via the WindowManager shell command.
     * Sensor-based modes are handled externally by RotationService.
     */
    fun setRotationMode(mode: RotationMode): Boolean {
        return when {
            mode == RotationMode.AUTO -> runCommand("cmd", "window", "user-rotation", "free")
            mode.surfaceRotation != null -> applyRotationLock(mode.surfaceRotation)
            else -> true
        }
    }

    fun applyRotationLock(rotation: Int): Boolean {
        return runCommand("cmd", "window", "user-rotation", "lock", "$rotation")
    }
}
