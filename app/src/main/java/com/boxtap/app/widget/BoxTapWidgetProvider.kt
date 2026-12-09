package com.boxtap.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.boxtap.app.R
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.system.ClipboardAndLaunchActivity
import com.boxtap.app.system.NotificationActionReceiver
import com.boxtap.app.system.systemErrorHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class BoxTapWidgetProvider : AppWidgetProvider() {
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
        private const val PENDING_FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + systemErrorHandler)
        private val updateLock = Mutex()

        fun updateAllWidgets(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, BoxTapWidgetProvider::class.java))
            if (ids.isNotEmpty()) scope.launch { updateWidgets(app, manager, ids) }
        }

        private suspend fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val graph = (context.applicationContext as? BoxTapGraphProvider)?.appGraph ?: return
            updateLock.withLock {
                val pending = graph.repository.getPendingList()
                for (id in ids) {
                    manager.updateAppWidget(id, createViews(context, id, pending.firstOrNull(), pending.size))
                }
            }
        }

        private fun createViews(context: Context, id: Int, item: PickupItem?, count: Int): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_boxtap)
            val hasPending = count > 0
            views.setTextViewText(R.id.widget_brand, item?.brand?.displayName ?: context.getString(R.string.app_name))
            views.setTextViewText(R.id.widget_count, "待取 $count 件")
            views.setInt(
                R.id.widget_count,
                "setBackgroundResource",
                if (hasPending) R.drawable.widget_count_pending else R.drawable.widget_count_empty,
            )
            views.setTextColor(R.id.widget_count, if (hasPending) Color.WHITE else Color.rgb(51, 65, 85))
            if (item == null) {
                views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                views.setViewVisibility(R.id.widget_code, View.GONE)
                views.setViewVisibility(R.id.widget_station, View.GONE)
                views.setViewVisibility(R.id.widget_mark_picked, View.GONE)
                val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                if (launchIntent != null) {
                    views.setOnClickPendingIntent(
                        R.id.widget_copy_area,
                        PendingIntent.getActivity(context, id, launchIntent, PENDING_FLAGS),
                    )
                }
                return views
            }

            views.setViewVisibility(R.id.widget_empty, View.GONE)
            views.setViewVisibility(R.id.widget_code, View.VISIBLE)
            views.setViewVisibility(R.id.widget_station, View.VISIBLE)
            views.setViewVisibility(R.id.widget_mark_picked, View.VISIBLE)
            views.setTextViewText(R.id.widget_code, item.code)
            val brandName = item.brand.displayName
            val stationName = item.stationName.removePrefix("$brandName · ").trim()
            views.setTextViewText(R.id.widget_station, stationName.ifBlank { brandName })
            views.setOnClickPendingIntent(
                R.id.widget_copy_area,
                PendingIntent.getActivity(
                    context,
                    id,
                    ClipboardAndLaunchActivity.createIntent(context, item.code, item.stationName, item.id, count, true),
                    PENDING_FLAGS,
                ),
            )
            views.setOnClickPendingIntent(
                R.id.widget_mark_picked,
                PendingIntent.getBroadcast(
                    context, id, NotificationActionReceiver.createIntent(context, item.id), PENDING_FLAGS,
                ),
            )
            return views
        }
    }
}
