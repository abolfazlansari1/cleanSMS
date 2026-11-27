package com.cleansms.app

import android.app.Application
import com.cleansms.app.receiver.Notifier

class CleanSmsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannels(this)
    }
}
