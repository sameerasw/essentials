package com.sameerasw.essentials.liveupdates

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class LiveUpdatesActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val source = intent.getStringExtra(EXTRA_SOURCE) ?: return
        val action = intent.getStringExtra(EXTRA_ACTION) ?: return
        LiveUpdatesEngine.onAction(source, action)
    }

    companion object {
        private const val EXTRA_SOURCE = "source"
        private const val EXTRA_ACTION = "action"

        fun intent(context: Context, source: String, action: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, LiveUpdatesActionReceiver::class.java)
                    .putExtra(EXTRA_SOURCE, source)
                    .putExtra(EXTRA_ACTION, action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
