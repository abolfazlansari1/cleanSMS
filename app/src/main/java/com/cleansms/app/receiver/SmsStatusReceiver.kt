package com.cleansms.app.receiver

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import com.cleansms.app.data.SmsType

class SmsStatusReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_SENT = "com.cleansms.app.SMS_SENT"
        const val ACTION_DELIVERED = "com.cleansms.app.SMS_DELIVERED"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.data ?: return
        val cr = context.contentResolver
        try {
            when (intent.action) {
                ACTION_SENT -> {
                    if (resultCode == Activity.RESULT_OK) {
                        cr.update(
                            uri, ContentValues().apply { put("type", SmsType.SENT) },
                            "type IN (${SmsType.OUTBOX},${SmsType.QUEUED})", null
                        )
                    } else {
                        cr.update(uri, ContentValues().apply { put("type", SmsType.FAILED) }, null, null)
                    }
                }
                ACTION_DELIVERED -> {
                    if (resultCode == Activity.RESULT_OK) {
                        cr.update(uri, ContentValues().apply { put("status", 0) }, null, null)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }
}
