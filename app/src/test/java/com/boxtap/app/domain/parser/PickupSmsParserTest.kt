package com.boxtap.app.domain.parser

import com.boxtap.app.domain.model.PickupStationBrand
import com.boxtap.app.domain.model.PickupStationBrand.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickupSmsParserTest {
    @Test fun jinlinbaoTentPickup() = assertPickup(
        "【近邻宝】凭13139到2号帐篷72小时取件取件。",
        "13139", JINLINBAO, location = "2号帐篷",
    )

    @Test fun jinlinbaoUniversityLockerPickup() = assertPickup(
        "【近邻宝】凭3356-8562到北科大10号柜超两天退回AB15取件。",
        "33568562", JINLINBAO, location = "北科大10号柜",
    )

    @Test fun jinlinbaoDestinationSuffixVariants() {
        for (suffix in listOf("48小时内取件", "24小时取件", "超2天取件", "超时退回后取件",
            "退回AB15取件", "ab15取件", "取件", "，请及时取件")) {
            assertPickup(
                "【近邻宝】凭 ３３５６–８５６２ 到 北科大10号柜${suffix}。",
                "33568562", JINLINBAO, location = "北科大10号柜",
            )
        }
    }

    @Test fun jinlinbaoLabeledNumericCodeDropsHyphen() = assertPickup(
        "【近邻宝】您的包裹已到北科大10号柜，取件码：356-856。",
        "356856", JINLINBAO,
    )

    @Test fun jinlinbaoUnlabeledCodeStillRequiresPickupContext() {
        assertNull(PickupSmsParser.parse("【近邻宝】凭95588到北科大10号柜取件。"))
        assertNull(PickupSmsParser.parse("【近邻宝】凭13139到北科大10号柜参加活动。"))
        assertNull(PickupSmsParser.parse("【近邻宝】凭13139到北科大10号柜取件，登录验证码为123456。"))
    }

    @Test fun jinlinbaoFourDigitCode() = assertPickup(
        "【近邻宝】您的【中通快递】包裹已存入XX大学近邻宝智能快递柜（3号柜）。取件码：5829，请于24小时内取走。",
        "5829", JINLINBAO, location = "3号柜", courier = "中通快递",
    )

    @Test fun jinlinbaoSixDigitCode() = assertPickup(
        "【近邻宝】您的快件已到达XX快递柜，取件码849201，地址：XX楼下快递柜。",
        "849201", JINLINBAO, location = "XX楼下快递柜",
    )

    @Test fun jinlinbaoEightDigitCode() = assertPickup(
        "近邻宝驿站通知：请凭取件码 39182704 到北门近邻宝驿站取件。",
        "39182704", JINLINBAO, location = "北门近邻宝驿站",
    )

    @Test fun jinlinbaoShelfCode() = assertPickup(
        "【近邻宝】您的包裹已到达近邻宝服务站，货架号/取件码：3-2-1048。",
        "3-2-1048", JINLINBAO,
    )

    @Test fun jinlinbaoLetterShelfCode() = assertPickup(
        "近邻宝包裹已到，取件码：【Ａ１－２０３】。",
        "A1-203", JINLINBAO,
    )

    @Test fun jinlinbaoUnhyphenatedMixedCode() = assertPickup(
        "您的包裹已存入近邻宝智能快递柜，开箱码：B390a。",
        "B390a", JINLINBAO,
    )

    @Test fun jinlinbaoWithServicePhone() = assertPickup(
        "【近邻宝】客服电话400-123-4567，包裹取件码：6731。",
        "6731", JINLINBAO,
    )

    @Test fun jinlinbaoWithTrackingNumber() = assertPickup(
        "【近邻宝】运单号123456789012345已到，凭取件码 391827 到XX路近邻宝快递柜取件。",
        "391827", JINLINBAO,
    )

    @Test fun cainiaoNumericShelfCode() = assertPickup(
        "【菜鸟驿站】您的韵达快递已到北门菜鸟驿站，取件码12-3-4056。",
        "12-3-4056", CAINIAO, location = "北门菜鸟驿站", courier = "韵达快递",
    )

    @Test fun cainiaoLetterShelfCode() = assertPickup(
        "【菜鸟裹裹】包裹已到，凭码 A-2-103 取件。",
        "A-2-103", CAINIAO,
    )

    @Test fun cainiaoDigits() = assertPickup(
        "菜鸟驿站包裹，请凭取件码 92713015 取件。",
        "92713015", CAINIAO,
    )

    @Test fun hivebox() = assertPickup(
        "【丰巢】您的顺丰速运快件已到丰巢快递柜，开箱码 842651。",
        "842651", HIVEBOX, location = "丰巢快递柜", courier = "顺丰速运",
    )

    @Test fun tuxi() = assertPickup(
        "【兔喜生活】极兔速递包裹已到，提货码 6-1-301。",
        "6-1-301", TUXI,
    )

    @Test fun mama() = assertPickup(
        "妈妈驿站通知，您的圆通快递包裹已入库，取货码 176345。",
        "176345", MAMA,
    )

    @Test fun jdLocker() = assertPickup(
        "【京东快递】包裹已到京东自提柜，取件码 764821。",
        "764821", JD,
    )

    @Test fun sudiyi() = assertPickup(
        "【中邮速递易】EMS包裹已到，取件码 739102。",
        "739102", SUDIYI, courier = "EMS",
    )

    @Test fun genericStation() = assertPickup(
        "德邦快递包裹已到东门代收点，凭码 12-3-405 领取。",
        "12-3-405", OTHER, location = "东门代收点",
    )

    @Test fun genericWithSecurityReminder() = assertPickup(
        "快递柜包裹取件码 1529，请妥善保存，切勿泄露。",
        "1529", OTHER,
    )

    @Test fun loginVerification() {
        assertNull(PickupSmsParser.parse("【近邻宝】您的登录验证码是 5829，请勿泄露。"))
    }

    @Test fun bankMessage() {
        assertNull(PickupSmsParser.parse("【某银行】转账动态码 849201，切勿泄露。"))
    }

    @Test fun paymentCode() {
        assertNull(PickupSmsParser.parse("您的包裹需要支付，支付校验码 5839，提货码 8312。"))
    }

    @Test fun lockerContextDoesNotBypassSecurityFilter() {
        assertNull(PickupSmsParser.parse("您的包裹需要支付，支付校验码 5839，提货码 8312。请在快递柜付款。"))
        for (keyword in listOf("付款", "转账", "银行", "登录", "验证码", "校验码", "动态码", "密码")) {
            assertNull(keyword, PickupSmsParser.parse("近邻宝快递柜：$keyword 5839，取件码 8312。"))
        }
    }

    @Test fun jinlinbaoPickupCodeDisclosureReminder() = assertPickup(
        "【近邻宝】您的包裹已到，取件码 8312。切勿泄露取件码。",
        "8312", JINLINBAO,
    )

    @Test fun marketingMessage() {
        assertNull(PickupSmsParser.parse("本店周年活动，立即领取优惠，活动提货码 6731。"))
    }

    @Test fun trackingNumberOnly() {
        assertNull(PickupSmsParser.parse("【中通快递】您的包裹运单号 123456789012345 已签收。"))
    }

    @Test fun trackingNumberAfterCodeLabel() {
        assertNull(PickupSmsParser.parse("【近邻宝】快递柜取件码：123456789012。"))
    }

    @Test fun servicePhoneAfterCodeLabel() {
        assertNull(PickupSmsParser.parse("快递柜取件码：400-123-4567。"))
    }

    @Test fun shortServiceNumberAfterCodeLabel() {
        assertNull(PickupSmsParser.parse("包裹取件码：95588。"))
    }

    @Test fun mobileAfterCodeLabel() {
        assertNull(PickupSmsParser.parse("快递柜取件码：13800138000。"))
    }

    @Test fun durationAfterCodeLabel() {
        assertNull(PickupSmsParser.parse("快递柜取件码：24小时内通知。"))
    }

    @Test fun calendarDateAfterCodeLabel() {
        assertNull(PickupSmsParser.parse("快递柜取件码：12月10日后发送。"))
    }

    @Test fun hyphenatedDateAfterCodeLabel() {
        assertNull(PickupSmsParser.parse("快递柜取件码：2026-12-10。"))
    }

    @Test fun invalidCandidateBeforeValidCode() = assertPickup(
        "快递柜取件码：95588，实际取货码：3849。",
        "3849", OTHER,
    )

    @Test fun multipleBrands() = assertPickup(
        "【近邻宝】您的京东快递包裹已到，取件码 3849。",
        "3849", JINLINBAO, courier = "京东快递",
    )

    @Test fun brandFromSender() {
        val result = requireNotNull(PickupSmsParser.parse("您的包裹取件码：2468。", "近邻宝"))
        assertEquals(JINLINBAO, result.brand)
        assertEquals("近邻宝", result.stationName)
    }

    @Test fun shortensLongAddress() {
        val address = "东".repeat(40)
        assertPickup("【近邻宝】取件码 2468，地址：$address。", "2468", JINLINBAO, location = address.take(32))
    }

    private fun assertPickup(
        message: String,
        code: String,
        brand: PickupStationBrand,
        location: String? = null,
        courier: String? = null,
    ) {
        val result = requireNotNull(PickupSmsParser.parse(message))
        assertEquals(code, result.code)
        assertEquals(brand, result.brand)
        assertEquals(message, result.rawMessage)
        location?.let {
            assertEquals(it, result.locationHint)
            assertEquals("${brand.displayName} · $it", result.stationName)
        }
        courier?.let { assertEquals(it, result.courierName) }
    }
}
