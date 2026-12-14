package com.example.kadai.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {

    @Test
    fun `accepts well formed emails`() {
        assertTrue(isValidEmail("alex@kadai.app"))
        assertTrue(isValidEmail("  maria.r+test@alu.ulpgc.es "))
        assertNull(emailError("alex@kadai.app"))
    }

    @Test
    fun `rejects malformed emails`() {
        assertFalse(isValidEmail("alex@kadai"))
        assertFalse(isValidEmail("alexkadai.app"))
        assertEquals("Escribe tu correo electrónico.", emailError(" "))
        assertNotNull(emailError("alex@"))
    }

    @Test
    fun `password needs at least six characters`() {
        assertNotNull(passwordError("12345"))
        assertNull(passwordError("123456"))
        assertEquals("Escribe tu contraseña.", passwordError(""))
    }

    @Test
    fun `confirmation must match`() {
        assertNull(confirmPasswordError("secreto", "secreto"))
        assertNotNull(confirmPasswordError("secreto", "secret0"))
    }

    @Test
    fun `username length is limited`() {
        assertNotNull(usernameError("Al"))
        assertNull(usernameError("Alex"))
        assertNotNull(usernameError("a".repeat(21)))
    }
}
