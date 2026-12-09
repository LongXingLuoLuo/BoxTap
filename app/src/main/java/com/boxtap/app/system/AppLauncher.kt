package com.boxtap.app.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.boxtap.app.domain.model.LaunchTarget
import java.net.URLEncoder

object AppLauncher {
    private const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"
    private const val WECHAT_PACKAGE = "com.tencent.mm"
    private const val ALIPAY_SCAN_URL = "alipays://platformapi/startapp?saId=10000007"

    fun launchForPickup(context: Context, target: LaunchTarget, matchedUrl: String?) {
        launch(context, target, matchedUrl, copiedCode = true)
    }

    fun openLockerUrl(context: Context, url: String, target: LaunchTarget) {
        launch(context, target, url, copiedCode = false)
    }

    private fun launch(context: Context, target: LaunchTarget, matchedUrl: String?, copiedCode: Boolean) {
        val url = matchedUrl?.trim()?.takeIf { it.isNotEmpty() }
        val failure = when (target) {
            LaunchTarget.NONE -> return
            LaunchTarget.ALIPAY_LOCKER, LaunchTarget.ALIPAY_LOCKER_ONLY -> {
                if (target == LaunchTarget.ALIPAY_LOCKER_ONLY && url == null) return
                when {
                    url != null && url.startsWith("weixin://", ignoreCase = true) -> {
                        if (start(context, viewIntent(url))) return
                        "未检测到微信 App"
                    }
                    else -> {
                        val intent = if (url != null && url.startsWith("alipays://", ignoreCase = true)) {
                            viewIntent(url)
                        } else {
                            val alipayUrl = if (url == null) {
                                ALIPAY_SCAN_URL
                            } else {
                                "$ALIPAY_SCAN_URL&qrcode=${URLEncoder.encode(url, "UTF-8")}"
                            }
                            viewIntent(alipayUrl).setPackage(ALIPAY_PACKAGE)
                        }
                        if (start(context, intent)) return
                        "未检测到支付宝"
                    }
                }
            }
            LaunchTarget.DIRECT_LINK -> {
                if (url == null || start(context, viewIntent(url))) return
                "无法打开柜点链接"
            }
            LaunchTarget.WECHAT -> {
                if (start(context, context.packageManager.getLaunchIntentForPackage(WECHAT_PACKAGE))) return
                "未检测到微信 App"
            }
        }
        val message = if (copiedCode) "$failure，已复制取件码" else failure
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private fun viewIntent(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url).normalizeScheme())

    private fun start(context: Context, intent: Intent?): Boolean {
        if (intent == null) return false
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
