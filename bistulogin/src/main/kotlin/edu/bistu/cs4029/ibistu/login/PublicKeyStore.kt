package edu.bistu.cs4029.ibistu.login

/**
 * SM2 公钥本地缓存。
 *
 * 统一认证的 `/api/reset/rules` 偶发 500（服务端 Redis 取值失败），
 * 缓存上一次取到的公钥即可在该接口故障时继续登录。
 */
interface PublicKeyStore {
    /** 读取上次成功获取的公钥，没有则返回 null。 */
    fun load(): String?

    /** 保存本次成功获取的公钥。 */
    fun save(publicKey: String)
}
