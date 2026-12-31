package edu.bistu.cs4029.ibistu.ykt

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ResultMetadataType
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class YktCryptoAndQrTest {

    @Test
    fun handleKeyAndDataJson_roundTrip() {
        val plain = """{"openid":"ABC1234567890XYZ","paytype":"1","orgid":"2"}"""
        val key = "a1B2c3D4e5F6g7H8"
        assertEquals(key, YktCrypto.handleKey(YktCrypto.handleKey(key, encrypt = true), encrypt = false))

        val wrapped = YktCrypto.wrapDataJson(plain, key)
        val unwrapped = YktCrypto.unwrapDataJson(wrapped)
        assertEquals(plain, unwrapped)
    }

    @Test
    fun extractOpenId_handlesFullUrlAndRawToken() {
        val token = "0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF"
        val url = "https://yktapp.bistu.edu.cn/#/pages/homepage/index/index?openid=$token&usertype=1"
        assertEquals(token, YktCrypto.extractOpenId(url))
        assertEquals(token, YktCrypto.extractOpenId(token))
        assertEquals("", YktCrypto.extractOpenId("not-valid"))
    }

    @Test
    fun qrCode_encodes5638HexAsPureByteModeWithoutEciLoss() {
        val hexCode = "5638010100112233445566778899AABBCCDDEEFF00FF807F"
        val expectedBytes = YktCrypto.hexToBytes(hexCode)
        val isoString = YktCrypto.payCodeToQrIsoString(hexCode)
        val matrix = QrCodeGenerator.encodeQrBitMatrix(isoString, sizePx = 320)

        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height) { i ->
            val x = i % width
            val y = i / width
            if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, height, pixels)))
        val decoded = QRCodeReader().decode(bitmap)

        @Suppress("UNCHECKED_CAST")
        val byteSegments = decoded.resultMetadata[ResultMetadataType.BYTE_SEGMENTS] as? List<ByteArray>
        assertNotNull("Expected BYTE_SEGMENTS in decoded QR metadata", byteSegments)
        assertEquals(1, byteSegments!!.size)
        assertArrayEquals(expectedBytes, byteSegments.first())
    }
}
