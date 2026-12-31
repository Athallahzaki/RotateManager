package com.zaki.rotationapp

import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import android.content.ComponentName
import android.service.quicksettings.TileService
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.drawable.toDrawable

/**
 * Transparent, dialog-themed Activity launched when the user LONG-PRESSES the QS tile.
 * Android fires [android.service.quicksettings.action.QS_TILE_PREFERENCES] on long-press,
 * and we register this Activity for that intent — making it appear as if the tile itself
 * has a native long-press popup.
 *
 * The Activity applies any selection and finishes immediately, so it feels instant.
 */
class TileMenuActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make the Activity window completely transparent — the dialog IS the UI
        window.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0.6f)

        showRotationSelectionDialog()
    }

    private fun showRotationSelectionDialog() {
        val dialog = Dialog(this, R.style.Theme_RotationApp_Dialog)
        dialog.window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())

        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_rotation_selector, null)
        dialog.setContentView(dialogView)

        // Settings cog → open the main activity
        dialogView.findViewById<View>(R.id.btn_open_settings)?.setOnClickListener {
            dialog.dismiss()
            startActivity(
                packageManager.getLaunchIntentForPackage(packageName)
                    ?.apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
            finish()
        }

        val modes = RotationMode.entries.toTypedArray()
        val currentMode = PreferencesHelper.getRotationMode(this)
        val gridView = dialogView.findViewById<GridView>(R.id.grid_rotation_options)

        gridView.adapter = object : BaseAdapter() {
            override fun getCount() = modes.size
            override fun getItem(position: Int) = modes[position]
            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val view = convertView
                    ?: LayoutInflater.from(this@TileMenuActivity)
                        .inflate(R.layout.item_rotation_option, parent, false)
                val mode = modes[position]
                view.findViewById<TextView>(R.id.text_option_label).text = mode.label
                view.findViewById<ImageView>(R.id.image_option_icon)
                    .setImageResource(mode.iconRes())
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
            finish()
        }

        dialog.setOnShowListener {
            dialog.window?.setLayout(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // If the user dismisses without picking, just close the Activity
        dialog.setOnDismissListener { finish() }

        dialog.show()
    }

    private fun applyRotationMode(mode: RotationMode) {
        PreferencesHelper.saveRotationMode(this, mode)
        if (mode.isSensorBased()) {
            RotationService.start(this, mode)
        } else {
            RotationService.stop(this)
            RotationController.applyRotationMode(this, mode)
        }
        try {
            TileService.requestListeningState(this, ComponentName(this, RotationTileService::class.java))
        } catch (_: Exception) {}
    }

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
