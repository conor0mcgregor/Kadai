package com.example.kadai.data.firebase

import com.example.kadai.domain.model.User
import com.example.kadai.domain.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Perfiles públicos en `users/{uid}`. El correo no se guarda en Firestore (dato
 * privado): solo se rellena para el propio usuario a partir de Firebase Auth.
 */
class FirebaseUserRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val media: FirebaseMediaStorage
) : UserRepository {

    private fun doc(uid: String) = firestore.collection(Fs.USERS).document(uid)

    override fun observeUser(uid: String): Flow<User?> =
        doc(uid).snapshotFlow().map { it.toUser() }

    override suspend fun getUser(uid: String): User? =
        if (uid.isBlank()) null else doc(uid).get().await().toUser()

    /** Solo el propio usuario puede editar su nombre y su foto (lo imponen las reglas). */
    override suspend fun saveUser(user: User) {
        val photoUrl = user.photoUrl?.let { location ->
            if (media.isLocal(location)) media.uploadAvatar(user.uid, location) else location
        }
        doc(user.uid).set(
            mapOf(
                "username" to user.username.trim(),
                "photoUrl" to photoUrl,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }

    /** La racha la mantiene el backend al cerrar cada reto; el cliente no puede escribirla. */
    override suspend fun updateStreak(uid: String, streak: Int) = Unit

    override suspend fun isAppAdmin(uid: String): Boolean =
        uid.isNotBlank() && runCatching {
            firestore.collection(Fs.ADMINS).document(uid).get().await().exists()
        }.getOrDefault(false)

    private fun DocumentSnapshot.toUser(): User? {
        if (!exists()) return null
        return User(
            uid = id,
            username = getString("username").orEmpty(),
            email = if (id == auth.currentUser?.uid) auth.currentUser?.email.orEmpty() else "",
            photoUrl = getString("photoUrl"),
            createdAt = millis("createdAt") ?: 0L,
            streak = getLong("streak")?.toInt() ?: 0
        )
    }
}
