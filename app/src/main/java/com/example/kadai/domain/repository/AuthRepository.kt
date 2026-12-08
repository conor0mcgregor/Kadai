package com.example.kadai.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Puerto de autenticación. Las implementaciones lanzan
 * [com.example.kadai.domain.model.AuthException] con un motivo del dominio.
 */
interface AuthRepository {
    /** Identificador del usuario con sesión iniciada, o `null` si no hay sesión. */
    val currentUserId: String?

    /** Emite el identificador del usuario cada vez que cambia la sesión. */
    fun observeSession(): Flow<String?>

    suspend fun signIn(email: String, password: String)

    /** Crea la cuenta y su perfil público. Devuelve el identificador del usuario. */
    suspend fun signUp(username: String, email: String, password: String): String

    /** Inicia sesión con el token de identidad de Google obtenido en la UI. */
    suspend fun signInWithGoogle(idToken: String)

    suspend fun sendPasswordReset(email: String)

    suspend fun signOut()

    /** Elimina la cuenta de autenticación. El historial en los grupos se conserva. */
    suspend fun deleteAccount()
}
