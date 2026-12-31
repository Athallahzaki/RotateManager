package com.zaki.rotationapp

import androidx.annotation.DrawableRes

enum class RotationMode(
    val id: Int,
    val label: String,
    @DrawableRes val iconRes: Int,
    val isSensorBased: Boolean = false,
    val surfaceRotation: Int? = null
) {
    AUTO(0, "Auto-Rotate", R.drawable.ic_rotate_auto),
    PORTRAIT(1, "Portrait", R.drawable.ic_portrait, surfaceRotation = 0),
    LANDSCAPE(2, "Landscape", R.drawable.ic_landscape, surfaceRotation = 1),
    REVERSE_PORTRAIT(3, "Reverse Port.", R.drawable.ic_reverse_portrait, surfaceRotation = 2),
    REVERSE_LANDSCAPE(4, "Reverse Land.", R.drawable.ic_reverse_landscape, surfaceRotation = 3),
    SENSOR_PORTRAIT(5, "Sens. Portrait", R.drawable.ic_sensor_portrait, isSensorBased = true),
    SENSOR_LANDSCAPE(6, "Sens. Landsc.", R.drawable.ic_sensor_landscape, isSensorBased = true),
    FULL_SENSOR(7, "Full Sensor", R.drawable.ic_full_sensor, isSensorBased = true);

    companion object {
        fun fromId(id: Int): RotationMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}
