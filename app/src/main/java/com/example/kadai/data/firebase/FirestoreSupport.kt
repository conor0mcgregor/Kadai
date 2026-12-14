package com.example.kadai.data.firebase

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import java.util.Date
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Utilidades compartidas por los adaptadores de Firestore.
 *
 * Las lecturas en tiempo real se exponen como `Flow` para que los repositorios de
 * Firebase mantengan el mismo comportamiento reactivo que los `Fake*Repository`.
 */

/**
 * Escucha un documento en tiempo real. Los errores (p. ej. permisos) cierran el flujo.
 *
 * Al cerrar sesión, las reglas rechazan los listeners que seguían abiertos sobre datos
 * privados del usuario. Ese rechazo es esperado y no debe tratarse como un fallo: el
 * flujo simplemente termina.
 */
internal fun DocumentReference.snapshotFlow(): Flow<DocumentSnapshot> = callbackFlow {
    val registration = addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
        if (error != null) {
            close(error.takeUnless { it.isExpectedAfterSignOut() })
        } else if (snapshot != null) {
            trySend(snapshot)
        }
    }
    awaitClose { registration.remove() }
}

/** Escucha una consulta en tiempo real. */
internal fun Query.snapshotFlow(): Flow<QuerySnapshot> = callbackFlow {
    val registration = addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
        if (error != null) {
            close(error.takeUnless { it.isExpectedAfterSignOut() })
        } else if (snapshot != null) {
            trySend(snapshot)
        }
    }
    awaitClose { registration.remove() }
}

/**
 * Lee una marca de tiempo en milisegundos. Mientras una escritura con
 * `serverTimestamp()` está pendiente se usa la estimación local, para no mostrar 0.
 */
internal fun DocumentSnapshot.millis(field: String): Long? =
    getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time

internal fun Long.toTimestamp(): Timestamp = Timestamp(Date(this))

/** Convierte un texto en un enum sin fallar si el backend añade valores nuevos. */
internal inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    this?.let { value -> enumValues<E>().firstOrNull { it.name == value } } ?: default

private fun Throwable.isExpectedAfterSignOut(): Boolean =
    isPermissionDenied() && FirebaseAuth.getInstance().currentUser == null

/** `true` si la excepción es una denegación de las reglas de seguridad. */
internal fun Throwable.isPermissionDenied(): Boolean =
    (this as? FirebaseFirestoreException)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED

/** Nombres de colecciones y campos, compartidos con las reglas y las Cloud Functions. */
internal object Fs {
    const val USERS = "users"
    const val ADMINS = "admins"
    const val FAVORITES = "favorites"
    const val NOTIFICATIONS = "notifications"
    const val DEVICES = "devices"
    const val GROUPS = "groups"
    const val MEMBERS = "members"
    const val PROOFS = "proofs"
    const val VOTES = "votes"
    const val REACTIONS = "reactions"
    const val VALIDATIONS = "validations"
    const val SCORES = "scores"
    const val INVITE_CODES = "inviteCodes"
    const val CHALLENGES = "challenges"
    const val DAILY_CHALLENGES = "dailyChallenges"

    /** Identificador determinista de la prueba de un usuario en una publicación diaria. */
    fun proofId(dailyChallengeId: String, userId: String) = "${dailyChallengeId}_$userId"
}
