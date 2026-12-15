package com.example.kadai.ui.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.usecase.MAX_PHOTO_BYTES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

/** Zona de recorte de una foto en coordenadas normalizadas (0..1) de la imagen ya orientada. */
data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    /** `true` si cubre (casi) toda la imagen: no hace falta recortar. */
    val isFull: Boolean
        get() = left <= EPSILON && top <= EPSILON && right >= 1f - EPSILON && bottom >= 1f - EPSILON

    companion object {
        private const val EPSILON = 0.005f
        val Full = CropRect()
    }
}

/**
 * Archivos de las pruebas capturadas con la cámara de la app.
 *
 * Todo se guarda en la caché privada (`cache/proof_captures`): nunca se lee de la galería ni
 * se escribe en ella, de modo que la única forma de obtener una prueba es hacerla en el momento.
 */
class ProofMediaEditor(context: Context) {

    private val appContext = context.applicationContext
    private val captureDir: File
        get() = File(appContext.cacheDir, CAPTURE_DIR).apply { mkdirs() }

    /** Archivo vacío donde la cámara guardará una foto o un vídeo nuevo. */
    fun newCaptureFile(mediaType: MediaType): File =
        File(captureDir, "${prefix(mediaType)}_${System.currentTimeMillis()}.${extension(mediaType)}")

    fun toLocation(file: File): String = Uri.fromFile(file).toString()

    fun fileOf(location: String): File? =
        Uri.parse(location).takeIf { it.scheme == "file" }?.path?.let(::File)

    /** Borra un archivo de captura descartado; ignora ubicaciones que no sean de la caché. */
    fun discard(location: String?) {
        val file = location?.let(::fileOf) ?: return
        if (file.parentFile == captureDir) file.delete()
    }

    /**
     * Borra capturas antiguas que ya se subieron o se abandonaron. Se conservan las recientes
     * porque en el modo demo la prueba enviada apunta directamente al archivo local.
     */
    suspend fun pruneOldCaptures(maxAgeMs: Long = PRUNE_AGE_MS) = withContext(Dispatchers.IO) {
        val limit = System.currentTimeMillis() - maxAgeMs
        captureDir.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.delete() }
    }

    fun sizeOf(location: String): Long? = fileOf(location)?.length()?.takeIf { it > 0L }

    suspend fun durationMs(location: String): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(appContext, Uri.parse(location))
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }

    /** Foto ya rotada según su EXIF, reducida para mostrarla en el editor de recorte. */
    suspend fun loadPreview(location: String, maxSide: Int = PREVIEW_MAX_SIDE): Bitmap =
        withContext(Dispatchers.IO) {
            decodeOriented(requireNotNull(fileOf(location)) { "La foto no es un archivo local." }, maxSide)
        }

    /**
     * Aplica [crop] a la foto capturada y devuelve la ubicación del resultado. Si no hay
     * recorte y la foto cabe en el límite, se usa el archivo original sin recomprimir.
     */
    suspend fun cropPhoto(location: String, crop: CropRect): String = withContext(Dispatchers.IO) {
        val source = requireNotNull(fileOf(location)) { "La foto no es un archivo local." }
        if (crop.isFull && source.length() <= MAX_PHOTO_BYTES) return@withContext location

        val bitmap = decodeOriented(source, OUTPUT_MAX_SIDE)
        val x = (crop.left * bitmap.width).roundToInt().coerceIn(0, bitmap.width - 1)
        val y = (crop.top * bitmap.height).roundToInt().coerceIn(0, bitmap.height - 1)
        val width = (crop.width * bitmap.width).roundToInt().coerceIn(1, bitmap.width - x)
        val height = (crop.height * bitmap.height).roundToInt().coerceIn(1, bitmap.height - y)
        val cropped = Bitmap.createBitmap(bitmap, x, y, width, height)

        val output = newCaptureFile(MediaType.PHOTO)
        output.outputStream().use { stream ->
            check(cropped.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
                "No se pudo guardar la foto recortada."
            }
        }
        if (cropped !== bitmap) cropped.recycle()
        bitmap.recycle()
        toLocation(output)
    }

    /**
     * Recorta el vídeo entre [startMs] y [endMs] con Media3 Transformer. Si el tramo es el
     * vídeo completo se devuelve el original. Debe llamarse desde una corrutina: el
     * Transformer se crea en el hilo principal, que es el que tiene `Looper`.
     */
    @OptIn(UnstableApi::class)
    suspend fun trimVideo(location: String, startMs: Long, endMs: Long, durationMs: Long): String {
        if (startMs <= TRIM_TOLERANCE_MS && endMs >= durationMs - TRIM_TOLERANCE_MS) return location
        val output = newCaptureFile(MediaType.VIDEO)
        val item = MediaItem.Builder()
            .setUri(location)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
            .build()

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val transformer = Transformer.Builder(appContext)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (continuation.isActive) continuation.resume(toLocation(output))
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            output.delete()
                            if (continuation.isActive) {
                                continuation.resumeWithException(
                                    IllegalStateException("No se pudo recortar el vídeo.", exportException)
                                )
                            }
                        }
                    })
                    .build()
                continuation.invokeOnCancellation {
                    transformer.cancel()
                    output.delete()
                }
                transformer.start(item, output.absolutePath)
            }
        }
    }

    private fun decodeOriented(file: File, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: error("No se pudo abrir la foto.")

        val orientation = runCatching {
            ExifInterface(file.absolutePath)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val scale = maxSide.toFloat() / max(decoded.width, decoded.height)
        val matrix = orientationMatrix(orientation) ?: Matrix()
        if (scale < 1f) matrix.postScale(scale, scale)
        if (matrix.isIdentity) return decoded
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    /** La cámara guarda la orientación (y el espejo de la frontal) en el EXIF. */
    private fun orientationMatrix(orientation: Int): Matrix? = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { postRotate(90f) }
        ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { postRotate(180f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { postRotate(270f) }
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { postScale(1f, -1f) }
        ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply { postRotate(90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply { postRotate(270f); postScale(-1f, 1f) }
        else -> null
    }

    private fun prefix(mediaType: MediaType) = if (mediaType == MediaType.PHOTO) "photo" else "video"
    private fun extension(mediaType: MediaType) = if (mediaType == MediaType.PHOTO) "jpg" else "mp4"

    private companion object {
        const val CAPTURE_DIR = "proof_captures"
        const val PRUNE_AGE_MS = 24L * 60 * 60 * 1000
        const val PREVIEW_MAX_SIDE = 1600
        const val OUTPUT_MAX_SIDE = 2560
        const val JPEG_QUALITY = 90
        const val TRIM_TOLERANCE_MS = 100L
    }
}
