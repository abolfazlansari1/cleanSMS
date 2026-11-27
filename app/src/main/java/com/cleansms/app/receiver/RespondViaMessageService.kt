package com.cleansms.app.receiver

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import com.cleansms.app.data.Prefs
import com.cleansms.app.data.SmsRepo

/** "Reply with message" after rejecting a call. */
class RespondViaMessageService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val data: Uri? = intent?.data
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT)
        if (data != null && !text.isNullOrBlank()) {
            val address = Uri.decode(data.schemeSpecificPart).substringBefore('?').trim()
            val app = applicationContext
            Thread {
                try {
                    SmsRepo.send(app, address, text, Prefs(app).settings().simSubId)
                } finally {
                    stopSelf(startId)
                }
            }.start()
        } else {
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }
}
