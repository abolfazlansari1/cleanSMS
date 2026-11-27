package com.cleansms.app.data

import android.app.Activity
import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import com.cleansms.app.receiver.SmsStatusReceiver
import java.util.concurrent.atomic.AtomicInteger

data class SimInfo(val subId: Int, val label: String)

object SmsRepo {
    private val SMS_URI: Uri = Uri.parse("content://sms")
    private val counter = AtomicInteger(1000)

    fun isDefaultApp(context: Context): Boolean =
        Telephony.Sms.getDefaultSmsPackage(context) == context.packageName

    fun loadAll(context: Context): List<Sms> {
        val out = ArrayList<Sms>()
        try {
            context.contentResolver.query(
                SMS_URI,
                arrayOf("_id", "thread_id", "address", "body", "date", "type", "read", "status"),
                "type != 3", null, "date DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    out.add(
                        Sms(
                            id = c.getLong(0),
                            threadId = c.getLong(1),
                            address = c.getString(2) ?: "",
                            body = c.getString(3) ?: "",
                            date = c.getLong(4),
                            type = c.getInt(5),
                            read = c.getInt(6) == 1,
                            status = c.getInt(7)
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
        return out
    }

    fun markRead(context: Context, ids: List<Long>) {
        if (ids.isEmpty()) return
        ids.chunked(400).forEach { chunk ->
            try {
                val v = ContentValues().apply { put("read", 1); put("seen", 1) }
                context.contentResolver.update(SMS_URI, v, "_id IN (${chunk.joinToString(",")})", null)
            } catch (_: Exception) {
            }
        }
    }

    fun delete(context: Context, ids: List<Long>) {
        ids.chunked(400).forEach { chunk ->
            try {
                context.contentResolver.delete(SMS_URI, "_id IN (${chunk.joinToString(",")})", null)
            } catch (_: Exception) {
            }
        }
    }

    /** Stores a received message in the system provider (only allowed for the default SMS app). */
    fun insertInbox(context: Context, address: String, body: String, date: Long, dateSent: Long, subId: Int): Long {
        return try {
            val v = ContentValues().apply {
                put("address", address)
                put("body", body)
                put("date", date)
                put("date_sent", dateSent)
                put("read", 0)
                put("seen", 0)
                put("type", SmsType.INBOX)
                if (subId >= 0) put("sub_id", subId)
            }
            val uri = context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, v)
            if (uri != null) ContentUris.parseId(uri) else -1L
        } catch (_: Exception) {
            -1L
        }
    }

    private fun smsManager(context: Context, subId: Int): SmsManager {
        return if (Build.VERSION.SDK_INT >= 31) {
            val base = context.getSystemService(SmsManager::class.java)
            if (subId >= 0) base.createForSubscriptionId(subId) else base
        } else {
            @Suppress("DEPRECATION")
            if (subId >= 0) SmsManager.getSmsManagerForSubscriptionId(subId) else SmsManager.getDefault()
        }
    }

    private fun statusIntent(context: Context, action: String, uri: Uri?, part: Int): PendingIntent {
        val i = Intent(context, SmsStatusReceiver::class.java).setAction(action)
        if (uri != null) i.data = uri
        i.putExtra("part", part)
        return PendingIntent.getBroadcast(
            context, counter.incrementAndGet(), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Sends an SMS and records it in the system provider. Returns true if handed to the radio layer. */
    fun send(context: Context, address: String, body: String, subId: Int): Boolean {
        val text = body.trim()
        if (text.isEmpty() || address.isBlank()) return false
        var uri: Uri? = null
        try {
            val v = ContentValues().apply {
                put("address", address)
                put("body", text)
                put("date", System.currentTimeMillis())
                put("read", 1)
                put("seen", 1)
                put("type", SmsType.OUTBOX)
                put("status", -1)
                if (subId >= 0) put("sub_id", subId)
            }
            uri = context.contentResolver.insert(Telephony.Sms.CONTENT_URI, v)
        } catch (_: Exception) {
        }
        return try {
            val mgr = smsManager(context, subId)
            val parts = mgr.divideMessage(text)
            val sent = ArrayList<PendingIntent>()
            val delivered = ArrayList<PendingIntent>()
            for (i in parts.indices) {
                sent.add(statusIntent(context, SmsStatusReceiver.ACTION_SENT, uri, i))
                delivered.add(statusIntent(context, SmsStatusReceiver.ACTION_DELIVERED, uri, i))
            }
            mgr.sendMultipartTextMessage(address, null, parts, sent, delivered)
            true
        } catch (_: Exception) {
            setType(context, uri, SmsType.FAILED)
            false
        }
    }

    fun setType(context: Context, uri: Uri?, type: Int) {
        if (uri == null) return
        try {
            context.contentResolver.update(uri, ContentValues().apply { put("type", type) }, null, null)
        } catch (_: Exception) {
        }
    }

    fun activeSims(context: Context): List<SimInfo> {
        return try {
            val sm = context.getSystemService(SubscriptionManager::class.java)
            val list = sm.activeSubscriptionInfoList ?: return emptyList()
            list.map {
                val name = it.displayName?.toString().orEmpty().ifBlank { "SIM" }
                SimInfo(it.subscriptionId, "سیم ${it.simSlotIndex + 1} (${name})")
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    val RESULT_OK = Activity.RESULT_OK
}
