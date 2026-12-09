package com.boxtap.app.domain.parser

import com.boxtap.app.domain.model.ParsedPickup
import com.boxtap.app.domain.model.PickupStationBrand
import java.text.Normalizer

object PickupSmsParser {
    private val stationBrands = listOf(
        PickupStationBrand.JINLINBAO to Regex("近邻宝"),
        PickupStationBrand.CAINIAO to Regex("菜鸟(?:驿站|裹裹)?"),
        PickupStationBrand.HIVEBOX to Regex("丰巢"),
        PickupStationBrand.TUXI to Regex("兔喜"),
        PickupStationBrand.MAMA to Regex("妈妈驿站"),
        PickupStationBrand.JD to Regex("京柜|京东(?:自提柜|快递柜)"),
        PickupStationBrand.SUDIYI to Regex("速递易"),
    )
    private val deliveryContext = Regex("快递|快件|包裹|驿站|自提柜|代收点|取件柜|取货柜|配送")
    private val security = Regex("验证码|校验码|动态码|登录|支付|付款|转账|银行|密码|实名|绑定")
    private val codeAfterLabel = Regex(
        """(?:取件码|提货码|取货码|开箱码|凭码)\s*[:=]?\s*[【\[("“「]?\s*([A-Za-z0-9]+(?:-[A-Za-z0-9]+)*)(?![A-Za-z0-9-])""",
    )
    private val plainCode = Regex("[A-Za-z0-9]{4,8}")
    private val shelfCode = Regex("[A-Za-z0-9]{1,8}(?:-[A-Za-z0-9]{1,8}){1,3}")
    private val invalidCode = Regex("""(?:400|800)-\d{3}-\d{4}|95\d{3}|\d{4}-\d{1,2}-\d{1,2}""")
    private val jinlinbaoPickup = Regex(
        """凭\s*([0-9]{4,8}(?:-[0-9]{2,6})?)\s*到\s*(?=[^。;!?！？\r\n]*取件(?!码|地址|地点))([^,。;!?！？\r\n]+)""",
    )
    private val jinlinbaoLocationEnd = Regex(
        """(?:(?:请于\s*)?(?:72|48|24)\s*小时|超[一二三两0-9]+\s*天|超时|退回|[A-Z]{1,3}[0-9]{1,3}\s*取件|取件)""",
        RegexOption.IGNORE_CASE,
    )
    private val jinlinbaoLabeledNumericCode = Regex("[0-9]{3,4}-[0-9]{3,4}")
    private val nonCodeSuffix = Regex("""^\s*(?:[年月日天]|小时|分钟|秒|点钟|[.:]\d|[-/]\d)""")
    private val courier = Regex(
        "顺丰(?:速运)?|中通(?:快递)?|圆通(?:速递|快递)?|韵达(?:快递)?|申通(?:快递)?|" +
            "极兔(?:速递|快递)?|京东(?:快递|物流)|(?:中国)?邮政|(?<![A-Z])EMS(?![A-Z])|" +
            "德邦(?:快递)?|菜鸟(?:速递|直送)?|百世(?:快递)?",
        RegexOption.IGNORE_CASE,
    )
    private val cabinetNumber = Regex("[A-Za-z0-9一二三四五六七八九十]+\\s*号柜")
    private val address = Regex("""(?:地址|取件地点|取件地址|柜机位置)\s*[:=]\s*([^,。;!！?？\r\n]+)""")
    private val destination = Regex(
        """(?:存入|送至|投递至|放在|到达|已到|前往|到|至|在)\s*([^,。;:!！?？\r\n]{0,64}?(?:快递柜|自提柜|取件柜|菜鸟驿站|驿站|代收点|服务站|快递超市))""",
    )
    private val locationEnd = Regex("取件码|提货码|取货码|开箱码|联系电话|客服电话|请于")

    fun parse(rawMessage: String, sender: String? = null): ParsedPickup? {
        val message = normalize(rawMessage)
        val senderName = normalize(sender.orEmpty())
        val brand = detectBrand(message, senderName)
        if (!deliveryContext.containsMatchIn(message) && brand == PickupStationBrand.OTHER) {
            return null
        }
        if (security.containsMatchIn(message)) {
            return null
        }

        val jinlinbaoDestination = if (brand == PickupStationBrand.JINLINBAO) {
            jinlinbaoPickup.findAll(message).firstNotNullOfOrNull { match ->
                val candidate = match.groupValues[1]
                val location = cleanLocation(match.groupValues[2], jinlinbaoLocationEnd)
                if (!invalidCode.matches(candidate) && location.isNotEmpty()) candidate to location else null
            }
        } else {
            null
        }
        val code = jinlinbaoDestination?.first ?: codeAfterLabel.findAll(message).firstNotNullOfOrNull { match ->
            val candidate = match.groupValues[1]
            val validFormat = plainCode.matches(candidate) || shelfCode.matches(candidate)
            val followingText = message.substring(match.range.last + 1)
            candidate.takeIf {
                validFormat && candidate.any(Char::isDigit) &&
                    !invalidCode.matches(candidate) && !nonCodeSuffix.containsMatchIn(followingText)
            }
        } ?: return null

        val location = jinlinbaoDestination?.second ?: findLocation(message)
        val normalizedCode = if (
            jinlinbaoDestination != null ||
            (brand == PickupStationBrand.JINLINBAO && jinlinbaoLabeledNumericCode.matches(code))
        ) code.replace("-", "") else code
        return ParsedPickup(
            code = normalizedCode,
            brand = brand,
            stationName = if (location.isEmpty()) brand.displayName else "${brand.displayName} · $location",
            courierName = courier.find(message.substringAfter('】'))?.value
                ?: courier.find(message)?.value.orEmpty(),
            locationHint = location,
            rawMessage = rawMessage,
        )
    }

    private fun detectBrand(message: String, sender: String): PickupStationBrand {
        val signature = message.trimStart().takeIf { it.startsWith('【') }
            ?.substringAfter('【')?.substringBefore('】').orEmpty()
        for (text in listOf(sender, signature, message)) {
            stationBrands.firstOrNull { (_, pattern) -> pattern.containsMatchIn(text) }
                ?.let { return it.first }
        }
        return if ("京东快递" in message || "京东快递" in sender) {
            PickupStationBrand.JD
        } else {
            PickupStationBrand.OTHER
        }
    }

    private fun findLocation(message: String): String {
        val location = cabinetNumber.find(message)?.value?.replace(" ", "")
            ?: address.find(message)?.groupValues?.get(1)
            ?: destination.find(message)?.groupValues?.get(1)
            ?: return ""
        return cleanLocation(location, locationEnd)
    }

    private fun cleanLocation(location: String, end: Regex): String =
        end.split(location, limit = 2).first()
            .trim(' ', '\t', '【', '】', '(', ')', '[', ']', '。', ',', ';', ':')
            .take(32)
            .trimEnd()
    private fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .replace('‐', '-')
        .replace('‑', '-')
        .replace('–', '-')
}
