package com.zaki.rotationapp

enum class RotationMode(val id: Int, val label: String) {
    AUTO(0, "Auto-Rotate"),
    PORTRAIT(1, "Portrait"),
    LANDSCAPE(2, "Landscape"),
    REVERSE_PORTRAIT(3, "Reverse Port."),
    REVERSE_LANDSCAPE(4, "Reverse Land."),
    SENSOR_PORTRAIT(5, "Sens. Portrait"),
    SENSOR_LANDSCAPE(6, "Sens. Landsc."),
    FULL_SENSOR(7, "Full Sensor");

    companion object {
        fun fromId(id: Int): RotationMode {
            return values().firstOrNull { it.id == id } ?: AUTO
        }
    }
}
