package com.example.kadai.domain.repository

import com.example.kadai.domain.model.User
import kotlinx.coroutines.flow.Flow

/**
 * Perfiles públicos de usuario.
 *
 * Si [User.photoUrl] contiene una URI local (`content://`) al guardar, la
 * implementación sube la imagen y guarda su URL remota.
 */
interface UserRepository {
    fun observeUser(uid: String): Flow<User?>
    suspend fun getUser(uid: String): User?
    suspend fun saveUser(user: User)
    suspend fun updateStreak(uid: String, streak: Int)
    /** Administrador de la aplicación (gestiona el catálogo de retos, RF-11). */
    suspend fun isAppAdmin(uid: String): Boolean
}
