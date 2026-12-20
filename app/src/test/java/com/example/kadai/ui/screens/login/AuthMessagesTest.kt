package com.example.kadai.ui.screens.login

import com.example.kadai.domain.model.AuthError
import com.example.kadai.domain.model.AuthException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthMessagesTest {
    @Test
    fun cancellingGoogleDoesNotShowAnError() {
        assertNull(AuthException(AuthError.CANCELLED).toGoogleSignInMessage())
        assertNull(CancellationException().toGoogleSignInMessage())
    }

    @Test
    fun googleFailuresDoNotSuggestAnIncorrectPassword() {
        for (error in listOf(AuthError.INVALID_CREDENTIALS, AuthError.USER_NOT_FOUND)) {
            assertTrue(AuthException(error).toGoogleSignInMessage().orEmpty().contains("Google"))
        }
        val offline = AuthException(AuthError.NETWORK)
        assertEquals(offline.toAuthMessage(), offline.toGoogleSignInMessage())
    }
}
