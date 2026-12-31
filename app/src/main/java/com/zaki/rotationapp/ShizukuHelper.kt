package com.zaki.rotationapp

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuHelper {

    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
    }

    fun hasPermission(): Boolean {
        if (!isShizukuAvailable()) return false
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * Executes a command via Shizuku's newProcess, accessed via reflection because
     * the compiled Shizuku 13.x artifact has restricted visibility on this method.
     *
     * Command args are passed as a proper array (e.g. "cmd", "window", "set-user-rotation", "lock", "0")
     * so the process is spawned directly — no shell or stdin piping required.
     */
    @Suppress("DiscouragedPrivateApi")
    fun runCommand(vararg args: String): Boolean {
        if (!hasPermission()) return false
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true

            // Re-create as a clean Array<String> (vararg is Array<out String> internally)
            val cmdArray: Array<String> = arrayOf(*args)
            val process = method.invoke(null, cmdArray, null, null) as Process

            process.waitFor() == 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Applies a fixed rotation mode via the WindowManager shell command.
     * Sensor-based modes (SENSOR_PORTRAIT, SENSOR_LANDSCAPE, FULL_SENSOR)
     * must be handled externally by RotationService, not here.
     */
    fun setRotationMode(mode: RotationMode) {
        when (mode) {
            RotationMode.AUTO -> {
                // Re-enable sensor-based free rotation
                runCommand("cmd", "window", "user-rotation", "free")
            }
            RotationMode.PORTRAIT -> {
                runCommand("cmd", "window", "user-rotation", "lock", "0")
            }
            RotationMode.LANDSCAPE -> {
                runCommand("cmd", "window", "user-rotation", "lock", "1")
            }
            RotationMode.REVERSE_PORTRAIT -> {
                runCommand("cmd", "window", "user-rotation", "lock", "2")
            }
            RotationMode.REVERSE_LANDSCAPE -> {
                runCommand("cmd", "window", "user-rotation", "lock", "3")
            }
            // Sensor modes: handled by RotationService's OrientationEventListener
            else -> {}
        }
    }
}