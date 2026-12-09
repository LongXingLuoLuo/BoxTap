package com.boxtap.app.system

import org.junit.Assert.assertEquals
import org.junit.Test

class PickupNotificationListenerServiceTest {
    @Test fun parsesEachConversationMessageWithItsOwnTimestamp() {
        val firstPickup = "【近邻宝】您的包裹已到 3号柜，取件码 8312。"
        val secondPickup = "【近邻宝】您的包裹已到 8号柜，取件码 5839。"
        val result = parsePickupNotification(
            "com.tencent.mm",
            secondPickup,
            listOf(
                NotificationMessage(firstPickup, 100L),
                NotificationMessage("请在快递柜付款，支付校验码 1234，提货码 1928。", 200L),
                NotificationMessage(secondPickup, 0L),
            ),
            postTime = 300L,
        )

        assertEquals(listOf("8312" to 100L, "5839" to 300L), result.map { (pickup, time) -> pickup.code to time })
    }

    @Test fun usesSummaryForRegularNotifications() {
        val result = parsePickupNotification(
            "example.courier", "近邻宝包裹已到，取件码 8312。", emptyList(), postTime = 100L,
        )

        assertEquals("8312", result.single().first.code)
        assertEquals(100L, result.single().second)
    }

    @Test fun conversationTitleSuppliesBrandWithoutChangingRawMessage() {
        val text = "取件码 8312。切勿泄露取件码。"
        val result = parsePickupNotification(
            "com.tencent.mm", "近邻宝", listOf(NotificationMessage(text, 50L)), postTime = 100L, title = "近邻宝",
        )

        val (pickup, time) = result.single()
        assertEquals("近邻宝", pickup.stationName)
        assertEquals(text, pickup.rawMessage)
        assertEquals(50L, time)
    }
}
