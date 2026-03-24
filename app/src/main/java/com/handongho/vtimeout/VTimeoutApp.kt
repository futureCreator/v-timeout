package com.handongho.vtimeout

import android.app.Application
import com.handongho.vtimeout.data.AppDatabase

class VTimeoutApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
}
