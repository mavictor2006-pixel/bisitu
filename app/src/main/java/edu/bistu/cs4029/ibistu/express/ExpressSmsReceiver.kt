package edu.bistu.cs4029.ibistu.express

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import edu.bistu.cs4029.ibistu.common.preferences.AppPreferences

/**
 * 快递短信监听器：收到各大快递平台短信后自动提取运单号，
 * 存入偏好设置供「快递」页展示。
 *
 * 覆盖：顺丰 / 中通 / 圆通 / 韵达 / 申通 / 京东 / EMS / 极兔 / 德邦 / 菜鸟。
 */
class ExpressSmsReceiver : BroadcastReceiver() {

    private val courierKeywords = arrayOf(
        "顺丰", "SF", "丰巢",
        "中通", "ZTO",
        "圆通", "YTO",
        "韵达", "YD",
        "申通", "STO",
        "京东物流", "京东快递", "JD",
        "ems", "邮政",
        "极兔", "J&T",
        "德邦", "DBL",
        "菜鸟", "pocopico",
        "运单号", "快递单号", "取件码"
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        try {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
            val fullText = messages.joinToString("") { it.messageBody ?: "" }
            if (fullText.isBlank()) return

            // 命中快递关键词才处理
            val isCourier = courierKeywords.any { kw -> fullText.contains(kw, ignoreCase = true) }
            if (!isCourier) return

            val number = extractTrackingNumber(fullText)
            if (number.isNullOrBlank()) return

            val prefs = AppPreferences(context)
            val current = prefs.expressNumbers.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (current.none { it.equals(number, ignoreCase = true) }) {
                prefs.expressNumbers = (current + number).joinToString("\n")
                Log.i(TAG, "express sms captured: $number")
            }
        } catch (e: Exception) {
            Log.w(TAG, "express sms parse failed: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "ExpressSms"

        private val labeledTrackingRegex = Regex(
            """(?:运单号|快递单号|单号|包裹号)[：:\s#]*([A-Za-z0-9]{8,22})"""
        )
        private val prefixedTrackingRegex = Regex(
            """\b((?:SF|YT|JT|JD|ZTO|STO|YD|EMS|DB|DPK)[A-Za-z0-9]{8,18})\b""",
            RegexOption.IGNORE_CASE
        )
        private val standaloneDigitsRegex = Regex("""(?<!\d)([1-9]\d{9,17})(?!\d)""")
        private val mobilePhoneRegex = Regex("""^1[3-9]\d{9}$""")

        /**
         * 从快递短信正文提取运单号，优先匹配显式标签与快递前缀，
         * 回退到纯数字时排除 11 位中国大陆手机号。
         */
        internal fun extractTrackingNumber(text: String): String? {
            labeledTrackingRegex.find(text)?.groupValues?.getOrNull(1)
                ?.trim()
                ?.takeIf { it.isNotBlank() && !mobilePhoneRegex.matches(it) }
                ?.let { return it }

            prefixedTrackingRegex.find(text)?.groupValues?.getOrNull(1)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }

            return standaloneDigitsRegex.findAll(text)
                .map { it.groupValues[1] }
                .firstOrNull { candidate -> !mobilePhoneRegex.matches(candidate) }
        }
    }
}
