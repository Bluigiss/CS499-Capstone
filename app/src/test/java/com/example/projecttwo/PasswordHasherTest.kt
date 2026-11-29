package com.example.projecttwo

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {
    // Each hash gets a unique salt, and only the matching password verifies.
    @Test
    fun hashesUseUniqueSaltsAndVerifyOnlyTheOriginalPassword() {
        val firstHash = PasswordHasher.hash("correct horse battery staple")
        val secondHash = PasswordHasher.hash("correct horse battery staple")

        assertNotEquals(firstHash, secondHash)
        assertTrue(PasswordHasher.verify("correct horse battery staple", firstHash))
        assertFalse(PasswordHasher.verify("incorrect password", firstHash))
    }

    // Malformed stored values must fail authentication without expensive work.
    @Test
    fun malformedHashesAreRejected() {
        assertFalse(PasswordHasher.verify("password", "not-a-password-hash"))
        assertFalse(PasswordHasher.verify("password", "pbkdf2-sha256:999999999:bad:bad"))
    }
}
