package com.boxtap.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.parser.PickupSmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val graph = (context.applicationContext as? BoxTapGraphProvider)?.appGraph ?: return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            ?.filterNotNull()
            ?.groupBy { it.originatingAddress }
            .orEmpty()
        if (messages.isEmpty()) return

        val result = goAsync()
        CoroutineScope(Dispatchers.IO + systemErrorHandler).launch {
            try {
                var inserted = false
                for ((sender, segments) in messages) {
                    val body = segments.joinToString("") { it.messageBody.orEmpty() }
                    val parsed = PickupSmsParser.parse(body, sender) ?: continue
                    val timestamp = segments.first().timestampMillis.takeIf { it > 0 }
                        ?: System.currentTimeMillis()
                    if (graph.repository.insertIfNew(parsed, PickupSource.SMS_BROADCAST, timestamp) != null) {
                        inserted = true
                    }
                }
                if (inserted) refreshPickupSurfaces(graph.systemActions)
            } finally {
                result.finish()
            }
        }
    }
}
