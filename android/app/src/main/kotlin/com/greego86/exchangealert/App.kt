package com.greego86.exchangealert

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        AppStore.init(this)
        Notifier.ensureChannel(this)
        AlertWorker.schedule(this)
    }
}
