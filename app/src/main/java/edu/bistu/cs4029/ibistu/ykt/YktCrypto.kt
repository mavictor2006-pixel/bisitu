package edu.bistu.cs4029.ibistu.ykt

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * 一卡通 H5（yktapp.bistu.edu.cn）接口加解密与付款码字节转换。
 * 对应前端 bundle 中的 effe / handleKey / wrapDataJson 逻辑。
 */
object YktCrypto {
    private const val KEY_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private val random = SecureRandom()

    fun generateKey(length: Int = 16): String =
        buildString(length) {
            repeat(length) { append(KEY_CHARS[random.nextInt(KEY_CHARS.length)]) }
        }

    fun handleKey(key: String, encrypt: Boolean): String {
        require(key.length == 16) { "AES key must be 16 chars, got ${key.length}" }
        return if (encrypt) {
            (key.substring(10) + key.substring(0, 10)).reversed()
        } else {
            val reversed = key.reversed()
            reversed.substring(6) + reversed.substring(0, 6)
        }
    }

    fun wrapDataJson(plainJson: String, key: String = generateKey()): String {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        val encoded = Base64.getEncoder().encodeToString(encrypted)
        return handleKey(key, encrypt = true) + encoded
    }

    fun unwrapDataJson(dataJson: String): String {
        require(dataJson.length > 16) { "Invalid datajson payload" }
        val key = handleKey(dataJson.substring(0, 16), encrypt = false)
        val encrypted = Base64.getDecoder().decode(dataJson.substring(16))
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    fun extractOpenId(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        val paramMatch = Regex("[?&]openid=([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE).find(trimmed)
        if (paramMatch != null) return paramMatch.groupValues[1]
        val bareMatch = Regex("openid=([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE).find(trimmed)
        if (bareMatch != null) return bareMatch.groupValues[1]
        return if (Regex("^[A-Za-z0-9_-]{16,}$").matches(trimmed)) trimmed else ""
    }

    fun hexToBytes(hex: String): ByteArray {
        val cleaned = hex.replace(Regex("\\s+"), "")
        require(cleaned.length % 2 == 0) { "Hex string length must be even" }
        return ByteArray(cleaned.length / 2) { i ->
            cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    /**
     * 若付款码以 "5638" 开头，则按十六进制原始字节转为 ISO-8859-1 字符串，
     * 供 ZXing 在不设置 CHARACTER_SET 的前提下以纯 Byte Mode 编码（与 yktapp 前端一致）。
     */
    fun payCodeToQrIsoString(code: String): String {
        val trimmed = code.trim()
        return if (trimmed.startsWith("5638") && trimmed.length % 2 == 0 &&
            trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        ) {
            String(hexToBytes(trimmed), Charsets.ISO_8859_1)
        } else {
            trimmed
        }
    }
}
