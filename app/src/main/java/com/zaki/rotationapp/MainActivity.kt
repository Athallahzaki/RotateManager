package com.zaki.rotationapp

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var txtShizukuStatus: TextView
    private lateinit var txtWriteSettingsStatus: TextView
    private lateinit var txtActiveMethod: TextView
    private lateinit var txtCurrentMode: TextView
    private lateinit var btnRequestShizuku: Button
    private lateinit var btnOpenWriteSettings: Button
    private lateinit var imgShizukuStatusIcon: ImageView
    private lateinit var imgWriteSettingsIcon: ImageView
    private lateinit var viewMethodDot: View

    private val modeButtons = mutableMapOf<RotationMode, Button>()

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        updateShizukuRow(result == PackageManager.PERMISSION_GRANTED)
        updateActiveMethodBadge()
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refreshAllStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener { refreshAllStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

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

    private fun refreshAllStatus() {
        updateShizukuRow(ShizukuHelper.hasPermission())
        updateWriteSettingsRow()
        updateActiveMethodBadge()
        updateCurrentModeUi(PreferencesHelper.getRotationMode(this))
    }

    private fun updateActiveMethodBadge() {
        val (color, label) = when (RotationController.getActiveMethod(this)) {
            RotationController.Method.SHIZUKU ->
                colorRes(R.color.status_success) to "${getString(R.string.active_method_prefix)} Shizuku"
            RotationController.Method.WRITE_SETTINGS ->
                colorRes(R.color.status_warning) to "${getString(R.string.active_method_prefix)} System Settings"
            RotationController.Method.NONE ->
                colorRes(R.color.status_error) to "No active method"
        }
        viewMethodDot.backgroundTintList = ColorStateList.valueOf(color)
        txtActiveMethod.setTextColor(color)
        txtActiveMethod.text = label
    }

    private fun updateShizukuRow(granted: Boolean) {
        when {
            !ShizukuHelper.isShizukuAvailable() ->
                applyRowStyle(
                    imgShizukuStatusIcon, txtShizukuStatus, btnRequestShizuku,
                    R.color.status_error, "Not running / not installed", "Open"
                )
            !granted ->
                applyRowStyle(
                    imgShizukuStatusIcon, txtShizukuStatus, btnRequestShizuku,
                    R.color.status_warning, "Permission required", "Authorize"
                )
            else ->
                applyRowStyle(
                    imgShizukuStatusIcon, txtShizukuStatus, btnRequestShizuku,
                    R.color.status_success, "Authorized", null
                )
        }
    }

    private fun updateWriteSettingsRow() {
        if (SettingsHelper.canWriteSettings(this)) {
            applyRowStyle(
                imgWriteSettingsIcon, txtWriteSettingsStatus, btnOpenWriteSettings,
                R.color.status_success, "Granted", null
            )
        } else {
            applyRowStyle(
                imgWriteSettingsIcon, txtWriteSettingsStatus, btnOpenWriteSettings,
                R.color.status_warning, "Not granted — tap to enable", getString(R.string.btn_open_settings)
            )
        }
    }

    private fun applyRowStyle(
        icon: ImageView,
        statusText: TextView,
        button: Button,
        colorResId: Int,
        status: String,
        buttonLabel: String?
    ) {
        val color = colorRes(colorResId)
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
            findViewById<Button>(id)?.let { button ->
                modeButtons[mode] = button
                button.setOnClickListener { onModeButtonClicked(mode) }
            }
        }
    }

    private fun updateCurrentModeUi(activeMode: RotationMode) {
        txtCurrentMode.text = "${getString(R.string.current_mode_label)} ${activeMode.label}"
        val selectedTint = ColorStateList.valueOf(colorRes(R.color.bg_option_selected))
        val normalTint = ColorStateList.valueOf(colorRes(R.color.surface_card))
        for ((mode, button) in modeButtons) {
            button.backgroundTintList = if (mode == activeMode) selectedTint else normalTint
        }
    }

    private fun onModeButtonClicked(mode: RotationMode) {
        if (mode.isSensorBased) {
            requestNotificationPermissionIfNeeded()
        }
        if (!RotationController.selectMode(this, mode)) {
            Toast.makeText(this, "Enable Shizuku or Modify system settings first", Toast.LENGTH_SHORT).show()
            return
        }
        updateCurrentModeUi(mode)
        Toast.makeText(this, "Applied: ${mode.label}", Toast.LENGTH_SHORT).show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_CODE_NOTIFICATIONS
            )
        }
    }

    private fun onShizukuButtonClicked() {
        if (!ShizukuHelper.isShizukuAvailable()) {
            openShizukuApp()
        } else if (!ShizukuHelper.hasPermission()) {
            try {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            } catch (_: Throwable) {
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
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, "No app store or browser available", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun colorRes(resId: Int) = ContextCompat.getColor(this, resId)

    companion object {
        private const val REQUEST_CODE_SHIZUKU = 1000
        private const val REQUEST_CODE_NOTIFICATIONS = 1001
    }
}
