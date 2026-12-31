package com.zaki.rotationapp

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Dialog-themed Activity launched when the user LONG-PRESSES the Quick Settings tile
 * via [android.service.quicksettings.action.QS_TILE_PREFERENCES].
 */
class TileMenuActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_rotation_selector)
        window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setFinishOnTouchOutside(true)

        findViewById<View>(R.id.btn_open_settings)?.setOnClickListener {
            packageManager.getLaunchIntentForPackage(packageName)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                ?.let { startActivity(it) }
            finish()
        }

        val modes = RotationMode.entries
        val currentMode = PreferencesHelper.getRotationMode(this)
        val gridView = findViewById<GridView>(R.id.grid_rotation_options)

        gridView.adapter = object : BaseAdapter() {
            override fun getCount() = modes.size
            override fun getItem(position: Int) = modes[position]
            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val view = convertView ?: LayoutInflater.from(this@TileMenuActivity)
                    .inflate(R.layout.item_rotation_option, parent, false)
                val mode = modes[position]
                view.findViewById<TextView>(R.id.text_option_label).text = mode.label
                view.findViewById<ImageView>(R.id.image_option_icon).setImageResource(mode.iconRes)
                view.setBackgroundResource(
                    if (mode == currentMode) R.drawable.bg_option_selected
                    else R.drawable.bg_option_normal
                )
                return view
            }
        }

        gridView.setOnItemClickListener { _, _, position, _ ->
            val selected = modes[position]
            if (!RotationController.selectMode(this, selected)) {
                Toast.makeText(
                    this,
                    "Enable Shizuku or Modify system settings first",
                    Toast.LENGTH_SHORT
                ).show()
            }
            finish()
        }
    }
}
