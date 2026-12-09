package com.boxtap.app.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.domain.model.PickupStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_MARK_PICKED_AND_NEXT) return
        val itemId = intent.getLongExtra(EXTRA_ITEM_ID, 0L)
        if (itemId <= 0L) return
        val app = context.applicationContext
        val graph = (app as? BoxTapGraphProvider)?.appGraph ?: return
        val result = goAsync()

        CoroutineScope(Dispatchers.IO + systemErrorHandler).launch {
            try {
                actionLock.withLock {
                    val repository = graph.repository
                    val wasPending = repository.getItemById(itemId)?.status == PickupStatus.PENDING
                    val nextItem = if (wasPending) repository.markPickedUp(itemId) else null
                    val pending = repository.getPendingList()
                    val next = pending.find { it.id == nextItem?.id } ?: pending.firstOrNull()
                    withContext(Dispatchers.Main) {
                        if (wasPending) {
                            val message = when {
                                next == null -> "全部包裹已取完"
                                writePickupCode(app, next.code) -> "已取！已复制下一个：${next.code}"
                                else -> "已取！点按下一个取件码即可复制"
                            }
                            Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
                        }
                    }
                    refreshPickupSurfaces(graph.systemActions)
                }
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val ACTION_MARK_PICKED_AND_NEXT = "com.boxtap.app.action.MARK_PICKED_AND_NEXT"
        const val EXTRA_ITEM_ID = ClipboardAndLaunchActivity.EXTRA_ITEM_ID
        private val actionLock = Mutex()

        internal fun createIntent(context: Context, itemId: Long): Intent =
            Intent(context, NotificationActionReceiver::class.java)
                .setAction(ACTION_MARK_PICKED_AND_NEXT)
                .setData(Uri.parse("boxtap://mark-picked/$itemId"))
                .putExtra(EXTRA_ITEM_ID, itemId)
    }
}
