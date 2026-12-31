package edu.bistu.cs4029.ibistu.express

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 快递短信运单号提取回归测试。 */
class ExpressSmsParserTest {

    @Test
    fun extractsLabeledTrackingNumberOverPhoneNumber() {
        val sms = "【菜鸟驿站】您的包裹已到达沙河驿站，快递单号：YT1234567890123，如有疑问请联系13812345678。"
        assertEquals("YT1234567890123", ExpressSmsReceiver.extractTrackingNumber(sms))
    }

    @Test
    fun extractsSfPrefixedTrackingNumber() {
        val sms = "【顺丰速运】运单SF1234567890123已派送至丰巢柜，取件码8844。"
        assertEquals("SF1234567890123", ExpressSmsReceiver.extractTrackingNumber(sms))
    }

    @Test
    fun extractsStandaloneDigitsWhenNotPhoneNumber() {
        val sms = "【中通快递】您的快件75812345678901已到达北京，请凭取件码1-2-34领取，电话18600001111。"
        assertEquals("75812345678901", ExpressSmsReceiver.extractTrackingNumber(sms))
    }

    @Test
    fun rejectsChineseMobilePhoneNumberAsTrackingNumber() {
        val sms = "【菜鸟驿站】您的包裹已到达，请凭取件码12-3-456领取，快递员电话13912345678。"
        assertNull(ExpressSmsReceiver.extractTrackingNumber(sms))
    }
}
