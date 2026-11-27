package com.cleansms.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.cleansms.app.data.Category
import com.cleansms.app.data.ContactsRepo
import com.cleansms.app.data.Group
import com.cleansms.app.data.Prefs
import com.cleansms.app.data.SmsRepo
import com.cleansms.app.filter.Classifier
import com.cleansms.app.util.Phone

class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (msgs.isEmpty()) return
        val subId = intent.getIntExtra("subscription", -1)
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                val byAddress = LinkedHashMap<String, MutableList<android.telephony.SmsMessage>>()
                for (m in msgs) {
                    val addr = m.displayOriginatingAddress ?: m.originatingAddress ?: ""
                    byAddress.getOrPut(addr) { ArrayList() }.add(m)
                }
                val prefs = Prefs(app)
                val settings = prefs.settings()
                val rules = prefs.rules()
                val names = ContactsRepo.loadNames(app)
                for ((addr, parts) in byAddress) {
                    val body = parts.joinToString("") { it.displayMessageBody ?: it.messageBody ?: "" }
                    val now = System.currentTimeMillis()
                    val id = SmsRepo.insertInbox(app, addr, body, now, parts.first().timestampMillis, subId)
                    val key = Phone.key(addr)
                    val contactName = names[key]
                    val auto = Classifier.classify(
                        addr, body, contactName != null, settings.spamKeywords, settings.importantKeywords
                    )
                    val cat = Classifier.applyRule(auto, rules[key])
                    val allowed = when (cat.group) {
                        Group.IMPORTANT -> true
                        Group.OTHER -> settings.notifyOther
                        Group.SPAM -> settings.notifySpam
                        Group.BLOCKED -> false
                    }
                    if (allowed) {
                        Notifier.show(app, key, addr, contactName ?: Phone.display(addr), body, cat, id)
                    }
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
