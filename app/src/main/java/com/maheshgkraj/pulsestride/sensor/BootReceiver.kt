package com.maheshgkraj.pulsestride.sensor

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val hasPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            if (hasPerm) {
                runCatching {
                    StepTrackingService.start(context)
                    Log.d("BootReceiver", "Restarted StepTrackingService on $action")
                }.onFailure { err ->
                    Log.w("BootReceiver", "Failed to start service on $action: ${err.message}")
                }
            }
        }
    }
}
