package `in`.dakia.sms.security

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure JDK PBKDF2-HMAC-SHA256 + AES-256-GCM password-based encryption for offline .dakia backups.
 * Follows OWASP MASVS-CRYPTO recommendations:
 *  - 210,000 PBKDF2-HMAC-SHA256 iterations
 *  - 128-bit random salt, 96-bit random GCM IV, 128-bit auth tag
 *  - Minimum 8-character passphrase
 *  - Strict input size cap (20 MB) to prevent OOM DoS
 *  - Zeroes sensitive key & password arrays after use
 */
object DakiaCrypto {
    private const val MAGIC = "DAKIA2:"
    private const val LEGACY_MAGIC = "DAKIA1:"
    private const val ITERATIONS_V2 = 210_000
    private const val ITERATIONS_V1 = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    const val MIN_PASSPHRASE_LENGTH = 8
    const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

    fun encryptBackup(plaintext: String, password: String): String {
        require(password.length >= MIN_PASSPHRASE_LENGTH) {
            "Passphrase must be at least $MIN_PASSPHRASE_LENGTH characters"
        }
        val plainBytes = plaintext.toByteArray(Charsets.UTF_8)
        require(plainBytes.size <= MAX_BACKUP_BYTES) { "Backup payload exceeds maximum safe size" }

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val keyBytes = deriveKeyBytes(password, salt, ITERATIONS_V2)

        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
            val ciphertext = cipher.doFinal(plainBytes)

            val combined = ByteArray(salt.size + iv.size + ciphertext.size)
            System.arraycopy(salt, 0, combined, 0, salt.size)
            System.arraycopy(iv, 0, combined, salt.size, iv.size)
            System.arraycopy(ciphertext, 0, combined, salt.size + iv.size, ciphertext.size)

            MAGIC + Base64.encodeToString(combined, Base64.NO_WRAP)
        } finally {
            keyBytes.fill(0)
            plainBytes.fill(0)
        }
    }

    fun decryptBackup(payload: String, password: String): String {
        require(payload.length <= MAX_BACKUP_BYTES * 2) { "Backup file exceeds maximum safe size" }
        val (iterations, encoded) = when {
            payload.startsWith(MAGIC) -> ITERATIONS_V2 to payload.removePrefix(MAGIC).trim()
            payload.startsWith(LEGACY_MAGIC) -> ITERATIONS_V1 to payload.removePrefix(LEGACY_MAGIC).trim()
            else -> throw IllegalArgumentException("Invalid Dakia backup file format")
        }
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        require(combined.size > SALT_BYTES + IV_BYTES + 16) { "Backup file is corrupted or truncated" }

        val salt = combined.copyOfRange(0, SALT_BYTES)
        val iv = combined.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
        val ciphertext = combined.copyOfRange(SALT_BYTES + IV_BYTES, combined.size)
        val keyBytes = deriveKeyBytes(password, salt, iterations)

        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } finally {
            keyBytes.fill(0)
        }
    }

    private fun deriveKeyBytes(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
