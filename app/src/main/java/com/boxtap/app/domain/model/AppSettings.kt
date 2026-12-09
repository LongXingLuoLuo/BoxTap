package com.boxtap.app.domain.model

enum class LaunchTarget {
    NONE,
    ALIPAY_LOCKER,
    ALIPAY_LOCKER_ONLY,
    DIRECT_LINK,
    WECHAT,
}

data class AppSettings(
    val autoLaunchTarget: LaunchTarget = LaunchTarget.NONE,
    val showOngoingNotification: Boolean = true,
)
