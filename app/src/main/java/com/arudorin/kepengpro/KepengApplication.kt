package com.arudorin.kepengpro

import android.app.Application
import com.google.firebase.FirebaseApp

class KepengApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // google-services.json supplies the options. Initialising explicitly makes
        // a missing/invalid config fail here rather than on the first sign-in tap.
        runCatching { FirebaseApp.initializeApp(this) }
    }
}
