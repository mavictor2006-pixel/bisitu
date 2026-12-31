package edu.bistu.cs4029.ibistu.login

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import edu.bistu.cs4029.ibistu.common.preferences.AppPreferences
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedCredentials(
    val studentId: String,
    val password: String
)

/**
 * 使用 Android Keystore（AES-256-GCM）在本机安全加密保存教务账号与密码，
 * 用于覆盖更新或 SSO 会话过期后的自动无感续登；仅在用户主动退出或密码被服务端拒绝时清除。
 */
object CredentialStore {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "bisitu_cred_aes_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    fun save(context: Context, studentId: String, password: String) {
        val cleanId = studentId.trim()
        if (cleanId.isBlank() || password.isEmpty()) return
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val encrypted = Base64.encodeToString(
                cipher.doFinal(password.toByteArray(Charsets.UTF_8)),
                Base64.NO_WRAP
            )
            val prefs = AppPreferences(context)
            prefs.savedStudentId = cleanId
            prefs.savedEncryptedPassword = "$iv:$encrypted"
        }
    }

    fun load(context: Context): SavedCredentials? {
        val prefs = AppPreferences(context)
        val studentId = prefs.savedStudentId.trim()
        val payload = prefs.savedEncryptedPassword
        if (studentId.isBlank() || payload.isBlank()) return null
        return runCatching {
            val parts = payload.split(':', limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = String(cipher.doFinal(encrypted), Charsets.UTF_8)
            if (plain.isEmpty()) null else SavedCredentials(studentId, plain)
        }.getOrNull()
    }

    fun clear(context: Context) {
        val prefs = AppPreferences(context)
        prefs.savedStudentId = ""
        prefs.savedEncryptedPassword = ""
    }
}
