package com.boxtap.app.widget

import android.content.Context
import android.content.Intent
import android.os.Binder
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.boxtap.app.R
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.domain.model.PickupItem
import com.boxtap.app.system.ClipboardAndLaunchActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class BoxTapWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        PickupListFactory(applicationContext)

    private class PickupListFactory(private val context: Context) : RemoteViewsFactory {
        @Volatile private var pending: List<PickupItem> = emptyList()

        override fun onCreate() = Unit

        override fun onDataSetChanged() {
            val token = Binder.clearCallingIdentity()
            try {
                val graph = (context as? BoxTapGraphProvider)?.appGraph ?: return
                pending = runBlocking(Dispatchers.IO) { graph.repository.getPendingList() }
            } finally {
                Binder.restoreCallingIdentity(token)
            }
        }

        override fun onDestroy() {
            pending = emptyList()
        }

        override fun getCount(): Int = pending.size

        override fun getViewAt(position: Int): RemoteViews? {
            val snapshot = pending
            val item = snapshot.getOrNull(position) ?: return null
            val brandName = item.brand.displayName
            val stationName = item.stationName.trim()
            val location = stationName.removePrefix(brandName).trimStart(' ', '·').trimEnd()
            val stationLabel = if (location.isBlank()) brandName else "$brandName · $location"

            return RemoteViews(context.packageName, R.layout.widget_boxtap_item).apply {
                setTextViewText(R.id.widget_item_code, item.code)
                setTextViewText(R.id.widget_item_station, stationLabel)
                setOnClickFillInIntent(
                    R.id.widget_item_copy_area,
                    itemIntent(BoxTapWidgetProvider.ITEM_ACTION_COPY, item.id)
                        .putExtra(ClipboardAndLaunchActivity.EXTRA_CODE, item.code)
                        .putExtra(ClipboardAndLaunchActivity.EXTRA_STATION, item.stationName)
                        .putExtra(ClipboardAndLaunchActivity.EXTRA_PENDING_COUNT, snapshot.size),
                )
                setOnClickFillInIntent(
                    R.id.widget_item_mark_picked,
                    itemIntent(BoxTapWidgetProvider.ITEM_ACTION_MARK_PICKED, item.id),
                )
            }
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = pending.getOrNull(position)?.id ?: -1L
        override fun hasStableIds(): Boolean = true

        private fun itemIntent(action: String, itemId: Long): Intent =
            Intent()
                .putExtra(BoxTapWidgetProvider.EXTRA_ITEM_ACTION, action)
                .putExtra(ClipboardAndLaunchActivity.EXTRA_ITEM_ID, itemId)
    }
}
