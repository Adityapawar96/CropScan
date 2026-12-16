package com.example.cropscan

import android.app.Application
import android.content.Context
import com.example.cropscan.di.appModules
import com.example.cropscan.util.LocaleHelper
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class CropScanApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@CropScanApp)
            modules(appModules)
        }
    }
}
