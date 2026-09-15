package com.example.mindview

import android.app.Application
import com.example.mindview.di.AppContainer

class MindViewApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
