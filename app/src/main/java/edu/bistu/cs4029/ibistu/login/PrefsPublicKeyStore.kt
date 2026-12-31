package edu.bistu.cs4029.ibistu.login

import android.content.Context
import androidx.core.content.edit

/**
 * 用 SharedPreferences 持久化 SM2 公钥。
 *
 * 统一认证 `/api/reset/rules` 故障时，登录可复用上次成功取到的公钥。
 */
class PrefsPublicKeyStore(context: Context) : PublicKeyStore {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(KEY_PUBLIC_KEY, null)

    override fun save(publicKey: String) {
        prefs.edit { putString(KEY_PUBLIC_KEY, publicKey) }
    }

    private companion object {
        const val PREFS_NAME = "login_public_key"
        const val KEY_PUBLIC_KEY = "sm2_public_key"
    }
}
