package com.boxtap.app.system

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.domain.model.LaunchTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ClipboardAndLaunchActivity : Activity() {
    private val scope = CoroutineScope(Dispatchers.Main + systemErrorHandler)
    private var codeToCopy: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        codeToCopy = intent.getStringExtra(EXTRA_CODE)?.takeIf { it.isNotBlank() }
        if (codeToCopy == null) close()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        val code = codeToCopy ?: return
        if (!hasFocus) return
        codeToCopy = null

        scope.launch {
            try {
                if (!writePickupCode(this@ClipboardAndLaunchActivity, code)) {
                    Toast.makeText(this@ClipboardAndLaunchActivity, "无法复制取件码", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                Toast.makeText(this@ClipboardAndLaunchActivity, "已复制：$code", Toast.LENGTH_SHORT).show()

                val graph = (applicationContext as? BoxTapGraphProvider)?.appGraph ?: return@launch
                val itemId = intent.getLongExtra(EXTRA_ITEM_ID, 0L)
                graph.systemActions.syncNotification(itemId)
                if (intent.getBooleanExtra(EXTRA_AUTO_LAUNCH, false)) {
                    val repository = graph.repository
                    val (target, matchedUrl) = withContext(Dispatchers.IO) {
                        val target = repository.getSettings().autoLaunchTarget
                        if (target == LaunchTarget.NONE) return@withContext target to null

                        val item = if (itemId > 0) repository.getItemById(itemId) else null
                        val matched = repository.findMatchingLockerLink(
                            stationName = item?.stationName ?: intent.getStringExtra(EXTRA_STATION).orEmpty(),
                            locationHint = item?.locationHint.orEmpty(),
                            rawMessage = item?.rawMessage.orEmpty(),
                        )
                        target to matched?.url
                    }
                    AppLauncher.launchForPickup(this@ClipboardAndLaunchActivity, target, matchedUrl)
                }
            } finally {
                close()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun close() {
        finish()
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_CODE = "com.boxtap.app.extra.CODE"
        const val EXTRA_STATION = "com.boxtap.app.extra.STATION"
        const val EXTRA_ITEM_ID = "com.boxtap.app.extra.ITEM_ID"
        const val EXTRA_AUTO_LAUNCH = "com.boxtap.app.extra.AUTO_LAUNCH"
        const val EXTRA_PENDING_COUNT = "com.boxtap.app.extra.PENDING_COUNT"

        fun createIntent(
            context: Context,
            code: String,
            stationName: String,
            itemId: Long,
            pendingCount: Int,
            autoLaunch: Boolean,
        ): Intent = Intent(context, ClipboardAndLaunchActivity::class.java)
            .setData(Uri.parse("boxtap://copy/$itemId/$autoLaunch"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            .putExtra(EXTRA_CODE, code)
            .putExtra(EXTRA_STATION, stationName)
            .putExtra(EXTRA_ITEM_ID, itemId)
            .putExtra(EXTRA_PENDING_COUNT, pendingCount)
            .putExtra(EXTRA_AUTO_LAUNCH, autoLaunch)
    }
}

internal fun writePickupCode(context: Context, code: String): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    return try {
        clipboard.setPrimaryClip(ClipData.newPlainText("BoxTap取件码", code))
        true
    } catch (_: SecurityException) {
        false
    }
}
