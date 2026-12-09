package com.boxtap.app.system

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.util.Log
import com.boxtap.app.domain.model.LaunchTarget
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.domain.repository.PickupRepository
import com.boxtap.app.domain.system.SystemActions
import com.boxtap.app.widget.BoxTapWidgetProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SystemActionsImpl(
    private val context: Context,
    private val repository: PickupRepository,
) : SystemActions {
    private val notification = PickupNotificationController(context)
    private val notificationSync = PickupNotificationSync(
        repository = repository,
        publish = { item, count -> notification.showOrUpdate(item, count, ongoing = true) },
        dismissNotification = notification::cancel,
    )

    override fun refreshWidget() {
        BoxTapWidgetProvider.updateAllWidgets(context)
    }

    override suspend fun syncNotification(preferredItemId: Long?) = notificationSync.refresh(preferredItemId)

    override fun copyCodeAndFeedback(
        code: String,
        stationName: String,
        pendingCount: Int,
        activeItem: PickupItem?,
        autoLaunch: Boolean,
    ) {
        context.startActivity(
            ClipboardAndLaunchActivity.createIntent(
                context, code, stationName, activeItem?.id ?: 0L, pendingCount, autoLaunch,
            ),
        )
    }

    override suspend fun scanRecentSms(days: Int): Int = SmsInboxScanner(context).scanRecentSms(days)

    override fun testOpenLockerLink(url: String, target: LaunchTarget) {
        AppLauncher.openLockerUrl(context, url, target)
    }

    override fun isNotificationListenerEnabled(): Boolean {
        val expected = ComponentName(context, PickupNotificationListenerService::class.java)
        return Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?.split(':')
            ?.any { ComponentName.unflattenFromString(it) == expected } == true
    }

    override fun requestPinWidget(): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        return try {
            manager.requestPinAppWidget(ComponentName(context, BoxTapWidgetProvider::class.java), null, null)
        } catch (_: IllegalStateException) {
            false
        }
    }
}

internal val systemErrorHandler = CoroutineExceptionHandler { _, error ->
    Log.e("BoxTapSystem", "System operation failed: ${error.javaClass.simpleName}")
}

internal suspend fun refreshPickupSurfaces(actions: SystemActions) {
    actions.refreshWidget()
    actions.syncNotification()
}

internal class PickupNotificationSync(
    private val repository: PickupRepository,
    private val publish: (PickupItem, Int) -> Unit,
    private val dismissNotification: () -> Unit,
) {
    private val mutex = Mutex()

    suspend fun refresh(preferredItemId: Long? = null) = mutex.withLock {
        val pending = repository.getPendingList()
        val settings = repository.getSettings()
        if (settings.showOngoingNotification && pending.isNotEmpty()) {
            val active = pending.find { it.id == preferredItemId } ?: pending.first()
            publish(active, pending.size)
        } else {
            dismissNotification()
        }
    }
}
