package com.cleansms.app.receiver

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.cleansms.app.MainActivity
import com.cleansms.app.R
import com.cleansms.app.data.Category
import com.cleansms.app.filter.Classifier
import com.cleansms.app.util.Phone

object Notifier {
    const val CH_IMPORTANT = "important"
    const val CH_OTHER = "other"
    const val CH_SPAM = "spam"
    const val KEY_REPLY = "reply_text"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_IMPORTANT, "پیام‌های مهم", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(NotificationChannel(CH_OTHER, "سایر پیام‌ها", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_SPAM, "پیام‌های تبلیغاتی", NotificationManager.IMPORTANCE_MIN))
    }

    @SuppressLint("MissingPermission")
    fun show(
        context: Context,
        key: String,
        address: String,
        title: String,
        body: String,
        category: Category,
        smsId: Long
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val channel = when (category) {
            Category.PERSONAL, Category.BANK, Category.OTP -> CH_IMPORTANT
            Category.OTHER -> CH_OTHER
            else -> CH_SPAM
        }
        val notifId = key.hashCode()

        val open = Intent(context, MainActivity::class.java)
            .setAction("com.cleansms.app.OPEN_THREAD")
            .putExtra("open_key", key)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPi = PendingIntent.getActivity(
            context, notifId, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(
                when (channel) {
                    CH_IMPORTANT -> NotificationCompat.PRIORITY_HIGH
                    CH_OTHER -> NotificationCompat.PRIORITY_LOW
                    else -> NotificationCompat.PRIORITY_MIN
                }
            )

        // mark as read
        if (smsId > 0) {
            val readPi = PendingIntent.getBroadcast(
                context, notifId + 1,
                Intent(context, NotificationActionReceiver::class.java)
                    .setAction(NotificationActionReceiver.ACTION_READ)
                    .putExtra("id", smsId).putExtra("notif", notifId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            b.addAction(0, "خوانده شد", readPi)
        }

        if (category == Category.OTP) {
            val code = Classifier.otpCode(body)
            if (code != null) {
                val copyPi = PendingIntent.getBroadcast(
                    context, notifId + 2,
                    Intent(context, NotificationActionReceiver::class.java)
                        .setAction(NotificationActionReceiver.ACTION_COPY)
                        .putExtra("code", code).putExtra("notif", notifId),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                b.addAction(0, "کپی کد", copyPi)
            }
        }

        if (category == Category.PERSONAL && Phone.canReply(address)) {
            val ri = RemoteInput.Builder(KEY_REPLY).setLabel("پاسخ").build()
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val replyPi = PendingIntent.getBroadcast(
                context, notifId + 3,
                Intent(context, NotificationActionReceiver::class.java)
                    .setAction(NotificationActionReceiver.ACTION_REPLY)
                    .putExtra("address", address).putExtra("notif", notifId),
                flags
            )
            b.addAction(NotificationCompat.Action.Builder(0, "پاسخ", replyPi).addRemoteInput(ri).build())
        }

        NotificationManagerCompat.from(context).notify(notifId, b.build())
    }
}
