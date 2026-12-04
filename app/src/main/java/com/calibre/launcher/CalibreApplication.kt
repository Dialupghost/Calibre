package com.calibre.launcher

import android.app.Application

class CalibreApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.appDiscoveryService.startObserving()
    }

    override fun onTerminate() {
        container.appDiscoveryService.stopObserving()
        container.synthClickAudio.release()
        super.onTerminate()
    }
}
