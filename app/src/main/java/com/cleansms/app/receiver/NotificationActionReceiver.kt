package com.cleansms.app.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.cleansms.app.data.Prefs
import com.cleansms.app.data.SmsRepo

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_READ = "com.cleansms.app.ACTION_READ"
        const val ACTION_COPY = "com.cleansms.app.ACTION_COPY"
        const val ACTION_REPLY = "com.cleansms.app.ACTION_REPLY"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val notif = intent.getIntExtra("notif", 0)
        when (intent.action) {
            ACTION_READ -> {
                val id = intent.getLongExtra("id", -1)
                val pending = goAsync()
                Thread {
                    try {
                        if (id > 0) SmsRepo.markRead(context.applicationContext, listOf(id))
                    } finally {
                        pending.finish()
                    }
                }.start()
                NotificationManagerCompat.from(context).cancel(notif)
            }
            ACTION_COPY -> {
                val code = intent.getStringExtra("code") ?: return
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("code", code))
                Toast.makeText(context, "کد کپی شد", Toast.LENGTH_SHORT).show()
                NotificationManagerCompat.from(context).cancel(notif)
            }
            ACTION_REPLY -> {
                val address = intent.getStringExtra("address") ?: return
                val text = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(Notifier.KEY_REPLY)?.toString()
                    ?: return
                val pending = goAsync()
                val app = context.applicationContext
                Thread {
                    try {
                        SmsRepo.send(app, address, text, Prefs(app).settings().simSubId)
                    } finally {
                        pending.finish()
                    }
                }.start()
                NotificationManagerCompat.from(context).cancel(notif)
            }
        }
    }
}
