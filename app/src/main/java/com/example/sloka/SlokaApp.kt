package com.example.sloka

import android.app.Application
import com.google.firebase.FirebaseApp

class SlokaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
    }
}
