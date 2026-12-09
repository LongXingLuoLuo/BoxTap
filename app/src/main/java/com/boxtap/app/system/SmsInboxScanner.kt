package com.boxtap.app.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import com.boxtap.app.di.BoxTapGraphProvider
import com.boxtap.app.domain.model.PickupSource
import com.boxtap.app.domain.parser.PickupSmsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SmsInboxScanner(private val context: Context) {
    suspend fun scanRecentSms(days: Int = 7): Int = withContext(Dispatchers.IO) {
        if (days <= 0 ||
            context.checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED
        ) return@withContext 0
        val graph = (context.applicationContext as? BoxTapGraphProvider)?.appGraph ?: return@withContext 0
        val earliestDate = System.currentTimeMillis() - days * 86_400_000L
        val projection = arrayOf(Telephony.Sms.BODY, Telephony.Sms.ADDRESS, Telephony.Sms.DATE)
        var inserted = 0
        try {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                "${Telephony.Sms.DATE} >= ?",
                arrayOf(earliestDate.toString()),
                "${Telephony.Sms.DATE} ASC",
            )?.use { cursor ->
                val bodyColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val addressColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val dateColumn = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                while (cursor.moveToNext()) {
                    val body = cursor.getString(bodyColumn) ?: continue
                    val parsed = PickupSmsParser.parse(body, cursor.getString(addressColumn)) ?: continue
                    if (graph.repository.insertIfNew(
                            parsed, PickupSource.SMS_INBOX_SCAN, cursor.getLong(dateColumn),
                        ) != null
                    ) {
                        inserted++
                    }
                }
            }
        } catch (_: SecurityException) {
            // READ_SMS can be revoked while the inbox is being read.
        }
        if (inserted > 0) refreshPickupSurfaces(graph.systemActions)
        inserted
    }
}
