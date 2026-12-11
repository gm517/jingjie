package com.yinzijun.focusguard.core.security

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 应用锁密码：PBKDF2-HMAC-SHA256 + 随机盐，只存哈希。
 * 存储格式 `迭代次数$盐$哈希`（Base64），换机拷走这份偏好也推不出明文。
 */
object Passcode {

    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH = 256
    private const val SALT_BYTES = 16

    fun hash(plain: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val digest = pbkdf2(plain, salt, ITERATIONS)
        return listOf(
            ITERATIONS.toString(),
            Base64.encodeToString(salt, Base64.NO_WRAP),
            Base64.encodeToString(digest, Base64.NO_WRAP)
        ).joinToString("$")
    }

    fun verify(plain: String, stored: String): Boolean {
        if (stored.isEmpty()) return false
        val parts = stored.split("$")
        if (parts.size != 3) return false
        val iterations = parts[0].toIntOrNull() ?: return false
        val salt = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false
        val actual = pbkdf2(plain, salt, iterations)
        return actual.size == expected.size && actual.indices.all { actual[it] == expected[it] }
    }

    /** 至少 4 位，纯数字也行——这是给自己上锁，不是给攻击者设防线。 */
    fun isValid(plain: String): Boolean = plain.length in 4..24

    private fun pbkdf2(plain: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(plain.toCharArray(), salt, iterations, KEY_LENGTH)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}