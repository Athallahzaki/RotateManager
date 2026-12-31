package com.zaki.rotationapp

import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    // ──────────────────────────────────────────────
    // Views
    // ──────────────────────────────────────────────

    private lateinit var txtShizukuStatus: TextView
    private lateinit var txtWriteSettingsStatus: TextView
    private lateinit var txtActiveMethod: TextView
    private lateinit var txtCurrentMode: TextView
    private lateinit var cardShizuku: CardView
    private lateinit var btnRequestShizuku: Button
    private lateinit var btnOpenWriteSettings: Button
    private lateinit var imgShizukuStatusIcon: ImageView
    private lateinit var imgWriteSettingsIcon: ImageView
    private lateinit var viewMethodDot: View

    // ──────────────────────────────────────────────
    // Shizuku listeners
    // ──────────────────────────────────────────────

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        updateShizukuRow(result == PackageManager.PERMISSION_GRANTED)
        updateActiveMethodBadge()
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refreshAllStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener { refreshAllStatus() }

    // ──────────────────────────────────────────────
    // Lifecycle
    // ──────────────────────────────────────────────

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        cardShizuku = findViewById(R.id.card_shizuku)
        txtShizukuStatus = findViewById(R.id.txt_shizuku_status)
        txtWriteSettingsStatus = findViewById(R.id.txt_write_settings_status)
        txtActiveMethod = findViewById(R.id.txt_active_method)
        txtCurrentMode = findViewById(R.id.txt_current_mode)
        btnRequestShizuku = findViewById(R.id.btn_request_shizuku)
        btnOpenWriteSettings = findViewById(R.id.btn_open_write_settings)
        imgShizukuStatusIcon = findViewById(R.id.img_shizuku_status_icon)
        imgWriteSettingsIcon = findViewById(R.id.img_write_settings_icon)
        viewMethodDot = findViewById(R.id.view_method_dot)

        btnRequestShizuku.setOnClickListener { onShizukuButtonClicked() }
        btnOpenWriteSettings.setOnClickListener { SettingsHelper.openWriteSettingsScreen(this) }

        setupModeButtons()

        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
    }

    override fun onResume() {
        super.onResume()
        refreshAllStatus()
    }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
    }

    // ──────────────────────────────────────────────
    // Status updates
    // ──────────────────────────────────────────────

    private fun refreshAllStatus() {
        updateShizukuRow(ShizukuHelper.hasPermission())
        updateWriteSettingsRow()
        updateActiveMethodBadge()
        txtCurrentMode.text = "Active Orientation: ${PreferencesHelper.getRotationMode(this).label}"
    }

    private fun updateActiveMethodBadge() {
        val (color, label) = when (RotationController.getActiveMethod(this)) {
            RotationController.Method.SHIZUKU        -> colorRes(R.color.status_success) to "Active method: Shizuku"
            RotationController.Method.WRITE_SETTINGS -> colorRes(R.color.status_warning) to "Active method: System Settings"
            RotationController.Method.NONE           -> colorRes(R.color.status_error)   to "No active method"
        }
        viewMethodDot.backgroundTintList = ColorStateList.valueOf(color)
        txtActiveMethod.setTextColor(color)
        txtActiveMethod.text = label
    }

    private fun updateShizukuRow(granted: Boolean) {
        cardShizuku.setCardBackgroundColor(colorRes(R.color.surface))
        when {
            !ShizukuHelper.isShizukuAvailable() ->
                applyRowStyle(imgShizukuStatusIcon, txtShizukuStatus, btnRequestShizuku,
                    R.color.status_error, "Not running / not installed", "Open")
            !granted ->
                applyRowStyle(imgShizukuStatusIcon, txtShizukuStatus, btnRequestShizuku,
                    R.color.status_warning, "Permission required", "Authorize")
            else ->
                applyRowStyle(imgShizukuStatusIcon, txtShizukuStatus, btnRequestShizuku,
                    R.color.status_success, "Authorized", null)
        }
    }

    private fun updateWriteSettingsRow() {
        if (SettingsHelper.canWriteSettings(this)) {
            applyRowStyle(imgWriteSettingsIcon, txtWriteSettingsStatus, btnOpenWriteSettings,
                R.color.status_success, "Granted", null)
        } else {
            applyRowStyle(imgWriteSettingsIcon, txtWriteSettingsStatus, btnOpenWriteSettings,
                R.color.status_warning, "Not granted — tap to enable", "Open Settings")
        }
    }

    /**
     * Applies a consistent colour theme to an icon + status text + optional action button.
     * Pass null for [buttonLabel] to hide the button.
     */
    private fun applyRowStyle(
        icon: ImageView,
        statusText: TextView,
        button: Button,
        colorRes: Int,
        status: String,
        buttonLabel: String?
    ) {
        val color = colorRes(colorRes)
        statusText.text = status
        statusText.setTextColor(color)
        icon.imageTintList = ColorStateList.valueOf(color)
        icon.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 26))
        if (buttonLabel != null) {
            button.text = buttonLabel
            button.visibility = View.VISIBLE
        } else {
            button.visibility = View.GONE
        }
    }

    // ──────────────────────────────────────────────
    // Mode buttons
    // ──────────────────────────────────────────────

    private fun setupModeButtons() {
        val buttonMap = mapOf(
            R.id.btn_mode_auto             to RotationMode.AUTO,
            R.id.btn_mode_portrait         to RotationMode.PORTRAIT,
            R.id.btn_mode_landscape        to RotationMode.LANDSCAPE,
            R.id.btn_mode_rev_portrait     to RotationMode.REVERSE_PORTRAIT,
            R.id.btn_mode_rev_landscape    to RotationMode.REVERSE_LANDSCAPE,
            R.id.btn_mode_sensor_portrait  to RotationMode.SENSOR_PORTRAIT,
            R.id.btn_mode_sensor_landscape to RotationMode.SENSOR_LANDSCAPE,
            R.id.btn_mode_full_sensor      to RotationMode.FULL_SENSOR
        )
        for ((id, mode) in buttonMap) {
            findViewById<Button>(id)?.setOnClickListener { onModeButtonClicked(mode) }
        }
    }

    private fun onModeButtonClicked(mode: RotationMode) {
        if (!RotationController.isAnyMethodAvailable(this)) {
            Toast.makeText(this, "Enable Shizuku or Modify system settings first", Toast.LENGTH_SHORT).show()
            return
        }
        applyRotationMode(mode)
    }

    private fun applyRotationMode(mode: RotationMode) {
        PreferencesHelper.saveRotationMode(this, mode)
        if (mode.isSensorBased()) {
            RotationService.start(this, mode)
        } else {
            RotationService.stop(this)
            RotationController.applyRotationMode(this, mode)
        }
        txtCurrentMode.text = "Active Orientation: ${mode.label}"
        Toast.makeText(this, "Applied: ${mode.label}", Toast.LENGTH_SHORT).show()
    }

    // ──────────────────────────────────────────────
    // Button handlers & navigation
    // ──────────────────────────────────────────────

    private fun onShizukuButtonClicked() {
        if (!ShizukuHelper.isShizukuAvailable()) {
            openShizukuApp()
        } else if (!ShizukuHelper.hasPermission()) {
            try {
                Shizuku.requestPermission(1000)
            } catch (e: Throwable) {
                Toast.makeText(this, "Failed to request Shizuku permission", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openShizukuApp() {
        val pkg = "moe.shizuku.privileged.api"
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch != null) {
            startActivity(launch)
            return
        }
        val storeUri = try {
            Uri.parse("market://details?id=$pkg")
        } catch (_: Exception) {
            Uri.parse("https://shizuku.rikka.app/download/")
        }
        startActivity(Intent(Intent.ACTION_VIEW, storeUri))
    }

    // ──────────────────────────────────────────────
    // Utility
    // ──────────────────────────────────────────────

    private fun colorRes(resId: Int) = ContextCompat.getColor(this, resId)

    private fun RotationMode.isSensorBased() =
        this == RotationMode.SENSOR_PORTRAIT ||
        this == RotationMode.SENSOR_LANDSCAPE ||
        this == RotationMode.FULL_SENSOR
}
