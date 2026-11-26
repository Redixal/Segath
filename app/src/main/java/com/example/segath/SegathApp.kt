package com.example.segath

import android.app.Application
import com.example.segath.data.AppContainer

class SegathApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
