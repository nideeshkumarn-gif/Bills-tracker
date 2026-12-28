package com.billstracker.app

import android.app.Application
import com.billstracker.app.notify.EveningReminder
import com.billstracker.app.notify.SpendNotifier

class BillsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SpendNotifier.createChannel(this)
        EveningReminder.createChannel(this)
        EveningReminder.schedule(this)
    }
}
