package com.boxtap.app.domain.system

import com.boxtap.app.domain.model.LaunchTarget
import com.boxtap.app.domain.model.PickupItem

interface SystemActions {
    fun refreshWidget()
    suspend fun syncNotification(preferredItemId: Long? = null)

    fun copyCodeAndFeedback(
        code: String,
        stationName: String,
        pendingCount: Int,
        activeItem: PickupItem?,
        autoLaunch: Boolean,
    )

    suspend fun scanRecentSms(days: Int = 7): Int
    fun isNotificationListenerEnabled(): Boolean
    fun requestPinWidget(): Boolean
    fun testOpenLockerLink(url: String, target: LaunchTarget)
}
