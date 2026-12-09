package com.boxtap.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.widget.RemoteViews
import com.boxtap.app.MainActivity
import com.boxtap.app.R
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.system.ClipboardAndLaunchActivity
import com.boxtap.app.system.NotificationActionReceiver
import com.boxtap.app.system.systemErrorHandler
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BoxTapWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WIDGET_ITEM_CLICK) {
            super.onReceive(context, intent)
            return
        }

        val clickToken = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
            .getString(EXTRA_CLICK_TOKEN, null)
        if (clickToken == null || intent.getStringExtra(EXTRA_CLICK_TOKEN) != clickToken) return

        val itemId = intent.getLongExtra(ClipboardAndLaunchActivity.EXTRA_ITEM_ID, 0L)
        if (itemId <= 0L) return

        when (intent.getStringExtra(EXTRA_ITEM_ACTION)) {
            ITEM_ACTION_COPY -> {
                val code = intent.getStringExtra(ClipboardAndLaunchActivity.EXTRA_CODE)
                    ?.takeIf { it.isNotBlank() } ?: return
                val stationName = intent.getStringExtra(ClipboardAndLaunchActivity.EXTRA_STATION).orEmpty()
                val pendingCount = intent.getIntExtra(ClipboardAndLaunchActivity.EXTRA_PENDING_COUNT, 0)
                context.startActivity(
                    ClipboardAndLaunchActivity.createIntent(context, code, stationName, itemId, pendingCount, true),
                )
            }
            ITEM_ACTION_MARK_PICKED -> context.sendBroadcast(NotificationActionReceiver.createIntent(context, itemId))
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val result = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                updateWidgets(app, appWidgetManager, appWidgetIds)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        internal const val EXTRA_ITEM_ACTION = "com.boxtap.app.extra.WIDGET_ITEM_ACTION"
        internal const val ITEM_ACTION_COPY = "copy"
        internal const val ITEM_ACTION_MARK_PICKED = "mark_picked"

        private const val ACTION_WIDGET_ITEM_CLICK = "com.boxtap.app.action.WIDGET_ITEM_CLICK"
        private const val EXTRA_CLICK_TOKEN = "com.boxtap.app.extra.WIDGET_CLICK_TOKEN"
        private const val WIDGET_PREFS = "boxtap_widget"
        private val emptyCountColor = Color.rgb(100, 116, 139)
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + systemErrorHandler)
        private val updateLock = Mutex()

        fun updateAllWidgets(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, BoxTapWidgetProvider::class.java))
            if (ids.isNotEmpty()) scope.launch { updateWidgets(app, manager, ids) }
        }

        @Suppress("DEPRECATION")
        private suspend fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val graph = (context.applicationContext as? BoxTapGraphProvider)?.appGraph ?: return
            updateLock.withLock {
                val count = graph.repository.getPendingList().size
                // Authenticate item clicks on the exported widget receiver, including after process restarts.
                val preferences = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
                val clickToken = preferences.getString(EXTRA_CLICK_TOKEN, null) ?: UUID.randomUUID().toString().also {
                    preferences.edit().putString(EXTRA_CLICK_TOKEN, it).apply()
                }
                for (id in ids) {
                    manager.updateAppWidget(id, createViews(context, id, count, clickToken))
                }
                manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
            }
        }

        @Suppress("DEPRECATION")
        private fun createViews(context: Context, id: Int, count: Int, clickToken: String): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_boxtap)
            val hasPending = count > 0
            views.setTextViewText(R.id.widget_count_number, count.toString())
            views.setInt(
                R.id.widget_count_panel,
                "setBackgroundResource",
                if (hasPending) R.drawable.widget_count_pending else R.drawable.widget_count_empty,
            )
            views.setTextColor(R.id.widget_count_number, if (hasPending) Color.WHITE else emptyCountColor)
            views.setTextColor(R.id.widget_count_label, if (hasPending) Color.argb(230, 255, 255, 255) else emptyCountColor)

            val launchIntent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val launch = PendingIntent.getActivity(
                context, id, launchIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_count_panel, launch)
            views.setOnClickPendingIntent(R.id.widget_empty, launch)

            val serviceIntent = Intent(context, BoxTapWidgetService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .setData(Uri.parse("boxtap://widget/list/$id"))
            views.setRemoteAdapter(R.id.widget_list, serviceIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)

            val clickIntent = Intent(context, BoxTapWidgetProvider::class.java)
                .setAction(ACTION_WIDGET_ITEM_CLICK)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(EXTRA_CLICK_TOKEN, clickToken)
            val template = PendingIntent.getBroadcast(
                context, id, clickIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            views.setPendingIntentTemplate(R.id.widget_list, template)
            return views
        }
    }
}
