package com.zaki.rotationapp

import android.app.Dialog
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.LayoutInflater
import android.view.OrientationEventListener
import android.view.Surface
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.drawable.toDrawable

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

    // ──────────────────────────────────────────────
    // Tile state
    // ──────────────────────────────────────────────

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
        tile.icon = Icon.createWithResource(this, currentMode.iconRes())
        tile.state = if (currentMode == RotationMode.AUTO) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.updateTile()
    }

    // ──────────────────────────────────────────────
    // Click handling
    // ──────────────────────────────────────────────

    override fun onClick() {
        super.onClick()
        if (!RotationController.isAnyMethodAvailable(this)) {
            showPermissionRequiredDialog()
            return
        }

        val currentMode = PreferencesHelper.getRotationMode(this)
        val physicalMode = getCurrentPhysicalRotationMode()

        val newMode = when {
            // Tapping when already locked to this exact orientation → unlock (toggle back to AUTO)
            currentMode == physicalMode -> RotationMode.AUTO
            // Tapping in AUTO, or locked to a different orientation → snap-lock to current physical
            else -> physicalMode
        }
        applyRotationMode(newMode)
    }

    /**
     * Reads the real-time physical device orientation directly from the hardware sensors.
     * This avoids any stale display rotation states in background services.
     */
    private fun getCurrentPhysicalRotationMode(): RotationMode {
        val orientation = lastObservedOrientation
        if (orientation != OrientationEventListener.ORIENTATION_UNKNOWN) {
            return when {
                orientation in 315..359 || orientation in 0..45  -> RotationMode.PORTRAIT
                orientation in 45..135                          -> RotationMode.REVERSE_LANDSCAPE
                orientation in 135..225                         -> RotationMode.REVERSE_PORTRAIT
                orientation in 225..315                         -> RotationMode.LANDSCAPE
                else                                            -> RotationMode.PORTRAIT
            }
        }

        // Fallback to display rotation if sensor event hasn't arrived yet
        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: (getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay

        val rotation = display?.rotation ?: Surface.ROTATION_0
        return when (rotation) {
            Surface.ROTATION_90  -> RotationMode.LANDSCAPE
            Surface.ROTATION_180 -> RotationMode.REVERSE_PORTRAIT
            Surface.ROTATION_270 -> RotationMode.REVERSE_LANDSCAPE
            else                 -> RotationMode.PORTRAIT
        }
    }

    // ──────────────────────────────────────────────
    // Rotation selection dialog
    // ──────────────────────────────────────────────

    private fun showRotationSelectionDialog() {
        val dialog = Dialog(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
        dialog.window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())

        val themedContext = ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_DayNight)
        val dialogView = LayoutInflater.from(themedContext)
            .inflate(R.layout.dialog_rotation_selector, null)
        dialog.setContentView(dialogView)

        dialogView.findViewById<View>(R.id.btn_open_settings)?.setOnClickListener {
            dialog.dismiss()
            openMainActivity()
        }

        val modes = RotationMode.entries.toTypedArray()
        val currentMode = PreferencesHelper.getRotationMode(this)
        val gridView = dialogView.findViewById<GridView>(R.id.grid_rotation_options)

        gridView.adapter = object : BaseAdapter() {
            override fun getCount() = modes.size
            override fun getItem(position: Int) = modes[position]
            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val view = convertView ?: LayoutInflater.from(this@RotationTileService)
                    .inflate(R.layout.item_rotation_option, parent, false)
                val mode = modes[position]
                view.findViewById<TextView>(R.id.text_option_label).text = mode.label
                view.findViewById<ImageView>(R.id.image_option_icon).setImageResource(mode.iconRes())
                view.setBackgroundResource(
                    if (mode == currentMode) R.drawable.bg_option_selected
                    else R.drawable.bg_option_normal
                )
                return view
            }
        }

        gridView.setOnItemClickListener { _, _, position, _ ->
            applyRotationMode(modes[position])
            dialog.dismiss()
        }

        dialog.setOnShowListener {
            dialog.window?.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // TileService.showDialog() anchors to the Quick Settings panel window token
        showDialog(dialog)
    }

    private fun applyRotationMode(mode: RotationMode) {
        PreferencesHelper.saveRotationMode(this, mode)
        if (mode.isSensorBased()) {
            RotationService.start(this, mode)
        } else {
            RotationService.stop(this)
            RotationController.applyRotationMode(this, mode)
        }
        updateTileState()
    }

    // ──────────────────────────────────────────────
    // Permission required dialog
    // ──────────────────────────────────────────────

    private fun showPermissionRequiredDialog() {
        val dialog = android.app.AlertDialog.Builder(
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

    // ──────────────────────────────────────────────
    // Navigation helper
    // ──────────────────────────────────────────────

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

    // ──────────────────────────────────────────────
    // Extensions
    // ──────────────────────────────────────────────

    private fun RotationMode.isSensorBased() =
        this == RotationMode.SENSOR_PORTRAIT ||
        this == RotationMode.SENSOR_LANDSCAPE ||
        this == RotationMode.FULL_SENSOR

    private fun RotationMode.iconRes(): Int = when (this) {
        RotationMode.AUTO             -> R.drawable.ic_rotate_auto
        RotationMode.PORTRAIT         -> R.drawable.ic_portrait
        RotationMode.LANDSCAPE        -> R.drawable.ic_landscape
        RotationMode.REVERSE_PORTRAIT -> R.drawable.ic_reverse_portrait
        RotationMode.REVERSE_LANDSCAPE-> R.drawable.ic_reverse_landscape
        RotationMode.SENSOR_PORTRAIT  -> R.drawable.ic_sensor_portrait
        RotationMode.SENSOR_LANDSCAPE -> R.drawable.ic_sensor_landscape
        RotationMode.FULL_SENSOR      -> R.drawable.ic_full_sensor
    }
}
