package com.curestream.mobile

import android.app.Application
import com.curestream.mobile.log.JsonLogger
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class CureStreamApp : Application() {
    @Inject lateinit var logger: JsonLogger

    override fun onCreate() {
        super.onCreate()
        logger.info("mobile.android", "op_start", "Aplicación CureStream iniciada")
    }
}
