package com.joduextended.app.ops

import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Sercomm JODU5164x WebUI login password challenge encoder.
 *
 * Matches `jodu5164x-data.sh`:
 *   HASH1 = HMAC_SHA256(key="$1$SERCOMM$", msg=password).hexLower()
 *   HASH2 = HMAC_SHA256(key="$1$SERCOMM$", msg=HASH1).hexLower()
 *   LOGIN_PWD = Base64(HASH2)
 */
object SercommCrypto {
    private const val ENC_KEY = "\$1\$SERCOMM\$"
    private const val HMAC_SHA256 = "HmacSHA256"

    fun encodeLoginPassword(password: String): String {
        val hash1 = hmacSha256Hex(ENC_KEY, password)
        val hash2 = hmacSha256Hex(ENC_KEY, hash1)
        return Base64.getEncoder().encodeToString(hash2.toByteArray(StandardCharsets.US_ASCII))
    }

    internal fun hmacSha256Hex(key: String, data: String): String {
        val mac = Mac.getInstance(HMAC_SHA256)
        mac.init(SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), HMAC_SHA256))
        val digest = mac.doFinal(data.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
