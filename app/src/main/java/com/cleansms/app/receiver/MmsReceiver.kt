package com.cleansms.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Required for default-SMS-app eligibility. MMS download/parsing is not implemented. */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Intentionally empty.
    }
}
