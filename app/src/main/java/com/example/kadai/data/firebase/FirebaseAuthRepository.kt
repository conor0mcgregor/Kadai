package com.example.kadai.data.firebase

import com.example.kadai.domain.model.AuthError
import com.example.kadai.domain.model.AuthException
import com.example.kadai.domain.repository.AuthRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Adaptador de [AuthRepository] sobre Firebase Authentication.
 *
 * Además de la cuenta crea el perfil público `users/{uid}`. Los errores de Firebase se
 * traducen a [AuthException] para que la UI no dependa del proveedor.
 */
class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val functions: FirebaseFunctions,
    /** Se ejecuta antes de cerrar sesión (p. ej. dar de baja el token push del dispositivo). */
    private val beforeSignOut: suspend (uid: String) -> Unit = {}
) : AuthRepository {

    override val currentUserId: String? get() = auth.currentUser?.uid

    override fun observeSession(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun signIn(email: String, password: String) = mapErrors {
        val user = requireNotNull(auth.signInWithEmailAndPassword(email.trim(), password).await().user)
        ensureProfile(user)
    }

    override suspend fun signUp(username: String, email: String, password: String): String = mapErrors {
        val user = requireNotNull(auth.createUserWithEmailAndPassword(email.trim(), password).await().user)
        ensureProfile(user, username.trim())
        user.uid
    }

    override suspend fun signInWithGoogle(idToken: String) = mapErrors {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val user = requireNotNull(auth.signInWithCredential(credential).await().user)
        ensureProfile(user)
    }

    override suspend fun sendPasswordReset(email: String) = mapErrors {
        auth.sendPasswordResetEmail(email.trim()).await()
        Unit
    }

    override suspend fun signOut() {
        unregisterDevice()
        auth.signOut()
    }

    /**
     * El borrado lo hace la Cloud Function `delete_account` con privilegios de servidor:
     * elimina el perfil y los datos privados, marca las membresías como inactivas
     * (conservando el historial de los grupos, RF-26) y borra la cuenta de Auth.
     */
    override suspend fun deleteAccount() = mapErrors {
        unregisterDevice()
        functions.getHttpsCallable("delete_account").call().await()
        auth.signOut()
    }

    private suspend fun unregisterDevice() {
        val uid = currentUserId ?: return
        // Sin red, una escritura de Firestore puede quedar pendiente indefinidamente.
        withTimeoutOrNull(3_000L) { beforeSignOut(uid) }
    }

    /** Recupera también los registros interrumpidos entre Auth y la creación del perfil. */
    private suspend fun ensureProfile(user: FirebaseUser, username: String? = null) {
        val profile = firestore.collection(Fs.USERS).document(user.uid)
        val name = username ?: user.displayName?.trim().orEmpty()
            .ifBlank { user.email?.substringBefore('@').orEmpty() }
            .take(MAX_USERNAME_LENGTH)
            .padEnd(MIN_USERNAME_LENGTH, '_')
        try {
            if (username != null) {
                user.updateProfile(userProfileChangeRequest { displayName = username }).await()
            }
            firestore.runTransaction { transaction ->
                if (!transaction.get(profile).exists()) {
                    transaction.set(
                        profile,
                        mapOf(
                            "username" to name,
                            "photoUrl" to user.photoUrl?.toString(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "streak" to 0
                        )
                    )
                }
                Unit
            }.await()
        } catch (error: Exception) {
            if (currentUserId == user.uid) withContext(NonCancellable) { signOut() }
            throw error
        }
    }

    private inline fun <T> mapErrors(block: () -> T): T =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: AuthException) {
            throw error
        } catch (error: Exception) {
            throw AuthException(error.toAuthError(), error)
        }

    private fun Exception.toAuthError(): AuthError = when (this) {
        is FirebaseAuthWeakPasswordException -> AuthError.WEAK_PASSWORD
        is FirebaseAuthUserCollisionException -> AuthError.EMAIL_IN_USE
        is FirebaseAuthRecentLoginRequiredException -> AuthError.REQUIRES_RECENT_LOGIN
        is FirebaseAuthInvalidUserException -> AuthError.USER_NOT_FOUND
        is FirebaseAuthInvalidCredentialsException ->
            if (errorCode == "ERROR_INVALID_EMAIL") AuthError.INVALID_EMAIL else AuthError.INVALID_CREDENTIALS
        is FirebaseNetworkException -> AuthError.NETWORK
        else -> AuthError.UNKNOWN
    }

    private companion object {
        const val MIN_USERNAME_LENGTH = 3
        const val MAX_USERNAME_LENGTH = 20
    }
}
