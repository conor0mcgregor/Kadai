package com.example.kadai.data.firebase

import android.content.ContentResolver
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.kadai.domain.model.MediaType
import com.google.firebase.storage.FirebaseStorage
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
        return upload("proofs/$dailyChallengeId/$uid", localUri, defaultType)
    }

    suspend fun uploadAvatar(uid: String, localUri: String): String =
        upload("users/$uid/avatar", localUri, "image/jpeg").downloadUrl

    suspend fun uploadGroupCover(groupId: String, localUri: String): String =
        upload("groups/$groupId/cover", localUri, "image/jpeg").downloadUrl

    /** Borra un archivo sustituido; si falla no es grave (solo ocupa espacio). */
    suspend fun deleteQuietly(storagePath: String) {
        if (storagePath.isBlank() || isLocal(storagePath)) return
        runCatching { storage.reference.child(storagePath).delete().await() }
    }

    private suspend fun upload(folder: String, localUri: String, defaultType: String): UploadedMedia {
        val uri = Uri.parse(localUri)
        val contentType = contentResolver.getType(uri) ?: defaultType
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(contentType)
            ?: defaultType.substringAfter('/')
        val path = "$folder/${System.currentTimeMillis()}.$extension"
        val reference = storage.reference.child(path)
        val metadata = StorageMetadata.Builder().setContentType(contentType).build()
        reference.putFile(uri, metadata).await()
        return UploadedMedia(storagePath = path, downloadUrl = reference.downloadUrl.await().toString())
    }
}
