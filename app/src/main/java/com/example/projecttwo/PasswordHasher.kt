package com.example.projecttwo

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Stores passwords as salted, deliberately slow PBKDF2 hashes.
internal object PasswordHasher {
    private const val SCHEME = "pbkdf2-sha256"
    private const val ITERATIONS = 600_000
    private const val MIN_ACCEPTED_ITERATIONS = 100_000
    private const val MAX_ACCEPTED_ITERATIONS = 1_000_000
    private const val SALT_LENGTH_BYTES = 16
    private const val KEY_LENGTH_BITS = 256

    private val secureRandom = SecureRandom()

    // Include the algorithm settings so stored hashes can be verified later.
    fun hash(password: String): String {
        val salt = ByteArray(SALT_LENGTH_BYTES)
        secureRandom.nextBytes(salt)
        val derivedKey = deriveKey(password, salt, ITERATIONS)
        return listOf(
            SCHEME,
            ITERATIONS.toString(),
            Base64.getEncoder().encodeToString(salt),
            Base64.getEncoder().encodeToString(derivedKey)
        ).joinToString(":")
    }

    // Bound stored iteration counts before deriving a key from untrusted data.
    fun verify(password: String, encoded: String): Boolean {
        if (password.isEmpty()) return false
        val parts = encoded.split(':')
        if (parts.size != 4 || parts[0] != SCHEME) return false

        val iterations = parts[1].toIntOrNull()
            ?.takeIf { it in MIN_ACCEPTED_ITERATIONS..MAX_ACCEPTED_ITERATIONS }
            ?: return false
        val salt = decode(parts[2]) ?: return false
        val expectedKey = decode(parts[3]) ?: return false
        if (salt.size != SALT_LENGTH_BYTES || expectedKey.size * 8 != KEY_LENGTH_BITS) return false

        val actualKey = deriveKey(password, salt, iterations)
        return MessageDigest.isEqual(expectedKey, actualKey)
    }

    private fun decode(value: String): ByteArray? =
        try {
            Base64.getDecoder().decode(value)
        } catch (_: IllegalArgumentException) {
            null
        }

    // Clear the temporary password copy after deriving the key.
    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }
}
