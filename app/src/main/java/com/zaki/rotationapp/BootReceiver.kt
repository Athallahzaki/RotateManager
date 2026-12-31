package com.zaki.rotationapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val mode = PreferencesHelper.getRotationMode(context)
            if (mode == RotationMode.SENSOR_PORTRAIT ||
                mode == RotationMode.SENSOR_LANDSCAPE ||
                mode == RotationMode.FULL_SENSOR) {
                // Sensor modes need the service running; RotationController is called
                // inside RotationService once it starts
                RotationService.start(context, mode)
            } else {
                if (RotationController.isAnyMethodAvailable(context)) {
                    RotationController.applyRotationMode(context, mode)
                }
            }
        }
    }
}
