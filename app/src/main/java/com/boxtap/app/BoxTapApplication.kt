package com.boxtap.app

import android.app.Application
import com.boxtap.app.data.local.BoxTapDatabase
import com.boxtap.app.data.preferences.AppPreferences
import com.boxtap.app.data.repository.PickupRepositoryImpl
import com.boxtap.app.di.BoxTapAppGraph
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.system.PickupNotificationController
import com.boxtap.app.system.SystemActionsImpl

class BoxTapApplication : Application(), BoxTapGraphProvider {
    override val appGraph: BoxTapAppGraph by lazy {
        val database = BoxTapDatabase.getInstance(this)
        val preferences = AppPreferences(this)
        object : BoxTapAppGraph {
            override val repository = PickupRepositoryImpl(
                database.pickupDao(),
                preferences,
                database.lockerLinkDao(),
            )
            override val systemActions = SystemActionsImpl(this@BoxTapApplication, repository)
        }
    }

    override fun onCreate() {
        super.onCreate()
        PickupNotificationController(this).ensureChannel()
    }
}
