package com.zaki.rotationapp

import android.content.Context

object PreferencesHelper {
    private const val PREFS_NAME = "rotation_app_prefs"
    private const val KEY_ROTATION_MODE = "rotation_mode"

    fun saveRotationMode(context: Context, mode: RotationMode) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ROTATION_MODE, mode.id)
            .apply()
    }

    fun getRotationMode(context: Context): RotationMode {
        val id = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_ROTATION_MODE, RotationMode.AUTO.id)
        return RotationMode.fromId(id)
    }
}
