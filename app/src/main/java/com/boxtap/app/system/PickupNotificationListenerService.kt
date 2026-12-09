package com.boxtap.app.system

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.domain.model.ParsedPickup
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.parser.PickupSmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PickupNotificationListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + systemErrorHandler)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val graph = (applicationContext as? BoxTapGraphProvider)?.appGraph ?: return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val summary = TEXT_KEYS.mapNotNull { extras.getCharSequence(it)?.toString()?.takeIf(String::isNotBlank) }
            .distinct()
            .joinToString("\n")
        val messages = BundleCompat.getParcelableArray(extras, Notification.EXTRA_MESSAGES, Bundle::class.java)
            .orEmpty()
            .filterIsInstance<Bundle>()
            .mapNotNull { message ->
                val text = message.getCharSequence("text")?.toString()?.takeIf(String::isNotBlank)
                    ?: return@mapNotNull null
                NotificationMessage(text, message.getLong("time"))
            }

        scope.launch {
            var inserted = false
            for ((parsed, timestamp) in parsePickupNotification(
                sbn.packageName, summary, messages, sbn.postTime, title,
            )) {
                if (graph.repository.insertIfNew(parsed, PickupSource.NOTIFICATION, timestamp) != null) {
                    inserted = true
                }
            }
            if (inserted) refreshPickupSurfaces(graph.systemActions)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        val TEXT_KEYS = listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
    }
}

internal data class NotificationMessage(val text: String, val time: Long)

private val notificationSourceHints = listOf("mms", "messaging", "sms", "jinlinbao")
private val notificationPickupHints = listOf("取件码", "提货码", "取货码", "开箱码", "凭码", "近邻宝", "丰巢", "菜鸟")

internal fun parsePickupNotification(
    packageName: String,
    summary: String,
    messages: List<NotificationMessage>,
    postTime: Long,
    title: String = "",
): List<Pair<ParsedPickup, Long>> {
    val sender = packageName.lowercase()
    val knownSource = sender == "com.tencent.mm" || notificationSourceHints.any { it in sender }
    val senderContext = if (messages.isEmpty()) packageName else "$packageName $title"
    return messages.ifEmpty { listOf(NotificationMessage(summary, postTime)) }.mapNotNull { message ->
        if (!knownSource && notificationPickupHints.none { it in message.text }) return@mapNotNull null
        val parsed = PickupSmsParser.parse(message.text, senderContext) ?: return@mapNotNull null
        parsed to (message.time.takeIf { it > 0 } ?: postTime)
    }
}
