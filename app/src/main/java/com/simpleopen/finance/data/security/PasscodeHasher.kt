package com.simpleopen.finance.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Derives and verifies salted PBKDF2-HMAC-SHA256 hashes for the independent
 * Simple Finance app lock PIN/password. Never stores or logs plaintext secrets.
 */
object PasscodeHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val DELIMITER = "$"

    fun hashPasscode(passcode: CharArray): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = derive(passcode, salt, ITERATIONS)
        val encoder = Base64.getEncoder()
        return listOf(
            "v1",
            ITERATIONS.toString(),
            encoder.encodeToString(salt),
            encoder.encodeToString(derived),
        ).joinToString(DELIMITER)
    }

    fun verifyPasscode(passcode: CharArray, storedHash: String): Boolean {
        val parts = storedHash.split(DELIMITER)
        if (parts.size != 4 || parts[0] != "v1") return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations < 10_000) return false
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { decoder.decode(parts[3]) }.getOrNull() ?: return false
        val actual = derive(passcode, salt, iterations)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun derive(passcode: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passcode, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
