package com.elevadormidia.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Abre o app quando o aparelho liga: depois de uma queda de energia, ninguém precisa ir até ele. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        context.startActivity(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
