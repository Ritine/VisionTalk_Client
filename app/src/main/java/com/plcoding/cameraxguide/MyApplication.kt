// This ARSDK import is required, otherwise the app will prompt to connect ring

package com.plcoding.cameraxguide

import android.app.Application
import android.util.Log
import com.rayneo.arsdk.android.MercurySDK

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Initialize Mercury SDK
        MercurySDK.init(this)

    }
}

