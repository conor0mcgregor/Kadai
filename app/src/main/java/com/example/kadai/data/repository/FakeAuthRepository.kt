package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.AuthError
import com.example.kadai.domain.model.AuthException
import com.example.kadai.domain.model.User
import com.example.kadai.domain.repository.AuthRepository
import com.example.kadai.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Autenticación en memoria para trabajar sin backend.
 * Acepta las cuentas de [MockData] con la contraseña [MockData.DEMO_PASSWORD].
 */
class FakeAuthRepository(
    private val userRepository: UserRepository,
    initialUserId: String? = null
) : AuthRepository {

    private val session = MutableStateFlow(initialUserId)
    private val passwords = MockData.users
        .associate { it.email.lowercase() to MockData.DEMO_PASSWORD }
        .toMutableMap()
    private val uidByEmail = MockData.users
        .associate { it.email.lowercase() to it.uid }
        .toMutableMap()

    override val currentUserId: String? get() = session.value

    override fun observeSession(): Flow<String?> = session.asStateFlow()

    override suspend fun signIn(email: String, password: String) {
        val key = email.trim().lowercase()
        val uid = uidByEmail[key] ?: throw AuthException(AuthError.INVALID_CREDENTIALS)
        if (passwords[key] != password) throw AuthException(AuthError.INVALID_CREDENTIALS)
        session.value = uid
    }

    override suspend fun signUp(username: String, email: String, password: String): String {
        val key = email.trim().lowercase()
        if (key in uidByEmail) throw AuthException(AuthError.EMAIL_IN_USE)
        val uid = "user_${System.currentTimeMillis()}"
        userRepository.saveUser(
            User(uid = uid, username = username.trim(), email = key, createdAt = System.currentTimeMillis())
        )
        uidByEmail[key] = uid
        passwords[key] = password
        session.value = uid
        return uid
    }

    override suspend fun signInWithGoogle(idToken: String) {
        session.value = MockData.currentUserId
    }

    override suspend fun sendPasswordReset(email: String) {
        if (email.trim().lowercase() !in uidByEmail) throw AuthException(AuthError.USER_NOT_FOUND)
    }

    override suspend fun signOut() {
        session.value = null
    }

    override suspend fun deleteAccount() {
        val uid = session.value ?: return
        uidByEmail.entries.removeAll { it.value == uid }
        session.value = null
    }
}
