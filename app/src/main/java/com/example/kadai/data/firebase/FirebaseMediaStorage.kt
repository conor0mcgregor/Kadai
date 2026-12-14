package com.example.kadai.data.firebase

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.example.kadai.domain.model.MediaType
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await

/** Archivo subido a Cloud Storage: ruta interna y URL de descarga con token. */
data class UploadedMedia(val storagePath: String, val downloadUrl: String)

/**
 * Subida de archivos a Cloud Storage. Las rutas siguen las reglas de `storage.rules`:
 * - `proofs/{dailyChallengeId}/{uid}/{archivo}`: pruebas (D-08: foto ≤ 10 MB, vídeo ≤ 50 MB).
 * - `users/{uid}/avatar/{archivo}`: foto de perfil.
 * - `groups/{groupId}/cover/{archivo}`: portada del grupo.
 * Los demás usuarios acceden a los archivos con la URL de descarga guardada en Firestore.
 */
class FirebaseMediaStorage(
    private val storage: FirebaseStorage,
    private val contentResolver: ContentResolver
) {

    /** `true` si [location] es un archivo del dispositivo que aún hay que subir. */
    fun isLocal(location: String): Boolean =
        location.startsWith("content://") || location.startsWith("file://")

    suspend fun uploadProof(
        dailyChallengeId: String,
        uid: String,
        mediaType: MediaType,
        localUri: String
    ): UploadedMedia {
        val defaultType = if (mediaType == MediaType.PHOTO) "image/jpeg" else "video/mp4"
        val maxBytes = if (mediaType == MediaType.PHOTO) MAX_PROOF_PHOTO_BYTES else MAX_PROOF_VIDEO_BYTES
        val sizeError = if (mediaType == MediaType.PHOTO) {
            "La foto supera el máximo permitido de 10 MB."
        } else {
            "El vídeo supera el máximo permitido de 50 MB."
        }
        return upload("proofs/$dailyChallengeId/$uid", localUri, defaultType, maxBytes, sizeError)
    }

    suspend fun uploadAvatar(uid: String, localUri: String): String =
        upload(
            folder = "users/$uid/avatar",
            localUri = localUri,
            defaultType = "image/jpeg",
            maxBytes = MAX_PROFILE_PHOTO_BYTES,
            sizeError = "La foto de perfil supera el máximo permitido de 5 MB."
        ).downloadUrl

    suspend fun uploadGroupCover(groupId: String, localUri: String): String =
        upload(
            folder = "groups/$groupId/cover",
            localUri = localUri,
            defaultType = "image/jpeg",
            maxBytes = MAX_GROUP_COVER_BYTES,
            sizeError = "La foto del grupo supera el máximo permitido de 5 MB."
        ).downloadUrl

    /** Borra un archivo sustituido; si falla no es grave (solo ocupa espacio). */
    suspend fun deleteQuietly(storagePath: String) {
        if (storagePath.isBlank() || isLocal(storagePath)) return
        runCatching { storage.reference.child(storagePath).delete().await() }
    }

    private suspend fun upload(
        folder: String,
        localUri: String,
        defaultType: String,
        maxBytes: Long,
        sizeError: String
    ): UploadedMedia {
        val uri = Uri.parse(localUri)
        val expectedType = defaultType.substringBefore('/')
        val contentType = contentResolver.getType(uri)
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase()
            ?.takeIf { it.startsWith("$expectedType/") && it.substringAfter('/').isNotBlank() }
            ?: defaultType
        val sizeBytes = querySize(uri)
        require(sizeBytes == null || sizeBytes <= maxBytes) { sizeError }
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(contentType)
            ?: defaultType.substringAfter('/')
        val path = "$folder/${System.currentTimeMillis()}.$extension"
        val reference = storage.reference.child(path)
        val metadata = StorageMetadata.Builder().setContentType(contentType).build()
        try {
            reference.putFile(uri, metadata).await()
        } catch (error: StorageException) {
            if (error.errorCode == StorageException.ERROR_NOT_AUTHORIZED) {
                throw IllegalStateException(
                    "Firebase Storage ha rechazado el archivo. Comprueba que tu sesión siga activa " +
                        "y que la foto o el vídeo respeten el tamaño máximo permitido.",
                    error
                )
            }
            throw error
        }
        return UploadedMedia(storagePath = path, downloadUrl = reference.downloadUrl.await().toString())
    }

    private fun querySize(uri: Uri): Long? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) cursor.getLong(index) else null
        }
    }.getOrNull() ?: runCatching {
        contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
            descriptor.length.takeIf { it >= 0L }
        }
    }.getOrNull()

    private companion object {
        const val MB = 1024L * 1024L
        const val MAX_PROOF_PHOTO_BYTES = 10L * MB
        const val MAX_PROOF_VIDEO_BYTES = 50L * MB
        const val MAX_PROFILE_PHOTO_BYTES = 5L * MB
        const val MAX_GROUP_COVER_BYTES = 5L * MB
    }
}
