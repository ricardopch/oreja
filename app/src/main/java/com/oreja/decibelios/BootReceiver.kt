package com.oreja.decibelios

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Abre la app automáticamente cuando la tablet termina de arrancar (si está activado en Ajustes). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Settings.load(context).autostart) {
            val launch = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
        }
    }
}
