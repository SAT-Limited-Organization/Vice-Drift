package com.example

import android.app.Application
import com.google.android.gms.games.PlayGamesSdk

class ViceDriftApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PlayGamesSdk.initialize(this)
    }
}
