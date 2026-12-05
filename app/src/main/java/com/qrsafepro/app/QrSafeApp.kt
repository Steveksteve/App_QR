package com.qrsafepro.app

import android.app.Application
import com.qrsafepro.app.work.AlertNotifier

class QrSafeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AlertNotifier.createChannel(this)
    }
}
