package com.boxtap.app.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.boxtap.app.R
import com.boxtap.app.domain.model.PickupItem

class PickupNotificationController(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        manager?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "待取件快捷切码", NotificationManager.IMPORTANCE_DEFAULT)
                .apply {
                    setSound(null, null)
                    enableVibration(false)
                },
        )
    }

    @SuppressLint("MissingPermission")
    fun showOrUpdate(activeItem: PickupItem?, pendingCount: Int, ongoing: Boolean) {
        val notificationManager = manager ?: return
        if (activeItem == null || pendingCount <= 0) {
            cancel()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        ensureChannel()

        val title = if (pendingCount > 1) {
            "取件码 ${activeItem.code}（还有 ${pendingCount - 1} 件）"
        } else {
            "取件码 ${activeItem.code}"
        }
        val body = listOf(activeItem.stationName, activeItem.courierName, activeItem.locationHint)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")
        val markLabel = if (pendingCount > 1) "已取 · 切下一个" else "标为已取"
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.widget_pickup_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setContentIntent(copyIntent(activeItem, pendingCount, autoLaunch = true))
            .addAction(
                Notification.Action.Builder(
                    null,
                    "复制纯码",
                    copyIntent(activeItem, pendingCount, autoLaunch = false),
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    markLabel,
                    PendingIntent.getBroadcast(
                        context,
                        0,
                        NotificationActionReceiver.createIntent(context, activeItem.id),
                        flags,
                    ),
                ).build(),
            )
            .build()
        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // The permission can be revoked after the check.
        }
    }

    fun cancel() {
        manager?.cancel(NOTIFICATION_ID)
    }

    private fun copyIntent(item: PickupItem, pendingCount: Int, autoLaunch: Boolean): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            ClipboardAndLaunchActivity.createIntent(
                context, item.code, item.stationName, item.id, pendingCount, autoLaunch,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val CHANNEL_ID = "boxtap_active_pickup"
        const val NOTIFICATION_ID = 1001
    }
}
