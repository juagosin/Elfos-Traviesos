package com.calleserpis.elfonavidenyo

import android.app.Application
import com.google.android.gms.ads.MobileAds
import com.google.firebase.FirebaseApp
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ElfoNavidenyo : Application() {

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        AppCheckInitializer.install()
        // Inicialización global del SDK de anuncios
        MobileAds.initialize(this)
    }
}
