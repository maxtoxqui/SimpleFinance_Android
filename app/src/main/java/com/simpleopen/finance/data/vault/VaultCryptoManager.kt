package com.simpleopen.finance.data.vault

import com.simpleopen.finance.data.local.AccountEntity
import com.simpleopen.finance.data.local.BudgetEntity
import com.simpleopen.finance.data.local.CategoryEntity
import com.simpleopen.finance.data.local.ExchangeRateEntity
import com.simpleopen.finance.data.local.RecurringRuleEntity
import com.simpleopen.finance.data.local.SavingsGoalEntity
import com.simpleopen.finance.data.local.TransactionEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class VaultSnapshot(
    val schemaVersion: Int = 1,
    val exportedAtEpochMillis: Long = System.currentTimeMillis(),
    val mainCurrencyCode: String = "USD",
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val recurringRules: List<RecurringRuleEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val exchangeRates: List<ExchangeRateEntity> = emptyList(),
)

/**
 * Portable, device-independent encrypted vault (.sfvault):
 * [4B Magic "SFV1"][1B FormatVersion=1][16B Salt][4B PBKDF2 Iterations][12B IV][AES-256-GCM Ciphertext + 16B Tag]
 *
 * The AES-256 key is derived strictly from the user's vault passphrase + random salt,
 * so backups can be decrypted on any new phone with Simple Finance without device-bound keys.
 */
object VaultCryptoManager {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'F'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val DEFAULT_ITERATIONS = 310_000
    private const val MIN_ITERATIONS = 50_000
    private const val MAX_ITERATIONS = 2_000_000
    private const val MAX_DECOMPRESSED_BYTES = 20 * 1024 * 1024 // 20 MB safety guard
    private const val HEADER_SIZE = 4 + 1 + SALT_BYTES + 4 + IV_BYTES

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encrypt(
        snapshot: VaultSnapshot,
        passphrase: CharArray,
        iterations: Int = DEFAULT_ITERATIONS,
    ): ByteArray {
        require(passphrase.size >= 6) { "Vault passphrase must be at least 6 characters" }
        val plainJson = json.encodeToString(snapshot).toByteArray(Charsets.UTF_8)
        val compressed = gzip(plainJson)

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val keyBytes = deriveAes256Key(passphrase, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            // Bind header metadata as Additional Authenticated Data (AAD)
            val header = buildHeader(salt, iterations, iv)
            cipher.updateAAD(header)
            val ciphertext = cipher.doFinal(compressed)

            ByteBuffer.allocate(header.size + ciphertext.size)
                .put(header)
                .put(ciphertext)
                .array()
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decrypt(vaultBytes: ByteArray, passphrase: CharArray): VaultSnapshot {
        require(vaultBytes.size > HEADER_SIZE + 16) { "Invalid or truncated vault file" }
        val buffer = ByteBuffer.wrap(vaultBytes)

        val magic = ByteArray(4).also { buffer.get(it) }
        require(magic.contentEquals(MAGIC)) { "Unrecognized vault header" }

        val version = buffer.get()
        require(version == FORMAT_VERSION) { "Unsupported vault version: $version" }

        val salt = ByteArray(SALT_BYTES).also { buffer.get(it) }
        val iterations = buffer.int
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "Invalid key derivation parameters" }

        val iv = ByteArray(IV_BYTES).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val header = vaultBytes.copyOfRange(0, HEADER_SIZE)
        val keyBytes = deriveAes256Key(passphrase, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(header)
            val compressed = cipher.doFinal(ciphertext)
            val plainBytes = gunzipBounded(compressed)
            json.decodeFromString<VaultSnapshot>(plainBytes.toString(Charsets.UTF_8))
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun buildHeader(salt: ByteArray, iterations: Int, iv: ByteArray): ByteArray =
        ByteBuffer.allocate(HEADER_SIZE)
            .put(MAGIC)
            .put(FORMAT_VERSION)
            .put(salt)
            .putInt(iterations)
            .put(iv)
            .array()

    private fun deriveAes256Key(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun gzip(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(data) }
        return out.toByteArray()
    }

    private fun gunzipBounded(compressed: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        GZIPInputStream(ByteArrayInputStream(compressed)).use { gis ->
            while (true) {
                val read = gis.read(buf)
                if (read == -1) break
                total += read
                require(total <= MAX_DECOMPRESSED_BYTES) { "Vault payload exceeds safety size limit" }
                out.write(buf, 0, read)
            }
        }
        return out.toByteArray()
    }
}
