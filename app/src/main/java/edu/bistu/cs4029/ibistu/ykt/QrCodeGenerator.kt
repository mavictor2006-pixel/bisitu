package edu.bistu.cs4029.ibistu.ykt

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrCodeGenerator {
    /**
     * 编码付款码为 BitMatrix。
     * 注意：刻意不设置 EncodeHintType.CHARACTER_SET，确保 ZXing 以纯 Byte Mode 输出原始字节，
     * 不插入 ECI 头，与 yktapp 前端扫码枪识别格式严格一致。
     */
    fun encodeQrBitMatrix(content: String, sizePx: Int = 720): BitMatrix {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L
        )
        return QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    }

    fun renderBitMatrixToBitmap(
        matrix: BitMatrix,
        darkColor: Int = Color.BLACK,
        lightColor: Int = Color.WHITE
    ): Bitmap {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) darkColor else lightColor
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    fun generatePaymentQrBitmap(code: String, sizePx: Int = 720): Bitmap {
        val qrContent = YktCrypto.payCodeToQrIsoString(code)
        val matrix = encodeQrBitMatrix(qrContent, sizePx)
        return renderBitMatrixToBitmap(matrix)
    }

    fun generateBarcodeBitmap(
        code: String,
        widthPx: Int = 720,
        heightPx: Int = 180
    ): Bitmap? = runCatching {
        val matrix = MultiFormatWriter().encode(code, BarcodeFormat.CODE_128, widthPx, heightPx)
        renderBitMatrixToBitmap(matrix)
    }.getOrNull()
}
