package com.boxtap.app.data.preferences

import android.content.Context
import com.boxtap.app.domain.model.AppSettings
import com.boxtap.app.domain.model.LaunchTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("boxtap_settings", Context.MODE_PRIVATE)
    private val mutableSettings = MutableStateFlow(readSettings())
    val settings = mutableSettings.asStateFlow()

    fun updateAutoLaunchTarget(target: LaunchTarget) {
        synchronized(preferences) {
            preferences.edit().putString(AUTO_LAUNCH_TARGET, target.name).apply()
            mutableSettings.value = readSettings()
        }
    }

    fun updateShowOngoingNotification(enabled: Boolean) {
        synchronized(preferences) {
            preferences.edit().putBoolean(SHOW_ONGOING_NOTIFICATION, enabled).apply()
            mutableSettings.value = readSettings()
        }
    }

    private fun readSettings(): AppSettings {
        val savedTarget = preferences.getString(AUTO_LAUNCH_TARGET, null)
        return AppSettings(
            autoLaunchTarget = when (savedTarget) {
                "JINLINBAO" -> LaunchTarget.ALIPAY_LOCKER
                else -> LaunchTarget.entries.firstOrNull { it.name == savedTarget } ?: LaunchTarget.NONE
            },
            showOngoingNotification = preferences.getBoolean(SHOW_ONGOING_NOTIFICATION, true),
        )
    }

    private companion object {
        const val AUTO_LAUNCH_TARGET = "autoLaunchTarget"
        const val SHOW_ONGOING_NOTIFICATION = "showOngoingNotification"
    }
}
