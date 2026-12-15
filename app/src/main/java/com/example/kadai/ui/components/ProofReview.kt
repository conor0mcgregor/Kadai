package com.example.kadai.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.kadai.domain.model.MediaType
import com.example.kadai.ui.media.CropRect
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.TextDisabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Tamaño mínimo del recorte de una foto (fracción de cada lado). */
private const val MIN_CROP_FRACTION = 0.15f

/** Duración mínima del tramo recortado de un vídeo. */
private const val MIN_TRIM_MS = 1_000f

/**
 * Revisión de la prueba recién capturada, antes de enviarla.
 *
 * Las fotos se pueden recortar arrastrando las esquinas, los bordes o el propio marco; los
 * vídeos se reproducen en bucle y se recortan eligiendo el tramo inicial y final. Nada se
 * modifica hasta pulsar "Usar": el procesado lo hace el llamador.
 */
@Composable
fun ProofReview(
    location: String,
    mediaType: MediaType,
    isProcessing: Boolean,
    errorMessage: String?,
    loadPhotoPreview: suspend (String) -> Bitmap,
    loadVideoDuration: suspend (String) -> Long?,
    onRetake: () -> Unit,
    onConfirmPhoto: (CropRect) -> Unit,
    onConfirmVideo: (startMs: Long, endMs: Long, durationMs: Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var crop by rememberSaveable(location, stateSaver = CropRectSaver) { mutableStateOf(CropRect.Full) }
    var trimStart by rememberSaveable(location) { mutableFloatStateOf(0f) }
    var trimEnd by rememberSaveable(location) { mutableFloatStateOf(-1f) }
    // -1: cargando · 0: duración desconocida (no se puede recortar) · >0: duración en ms.
    val durationMs by produceState(initialValue = -1L, location, mediaType) {
        value = if (mediaType == MediaType.VIDEO) loadVideoDuration(location)?.takeIf { it > 0 } ?: 0L else 0L
    }
    LaunchedEffect(durationMs) {
        if (durationMs > 0 && trimEnd < 0f) trimEnd = durationMs.toFloat()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, enabled = !isProcessing) {
                Icon(Icons.Outlined.Close, contentDescription = "Descartar y volver", tint = Color.White)
            }
            Text(
                text = if (mediaType == MediaType.PHOTO) "Revisa tu foto" else "Revisa tu vídeo",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            if (mediaType == MediaType.PHOTO && !crop.isFull) {
                TextButton(onClick = { crop = CropRect.Full }, enabled = !isProcessing) {
                    Text("Restablecer", color = PurpleSoft)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            if (mediaType == MediaType.PHOTO) {
                PhotoCropSection(
                    location = location,
                    crop = crop,
                    onCropChange = { if (!isProcessing) crop = it },
                    loadPhotoPreview = loadPhotoPreview
                )
            } else {
                VideoTrimPlayer(
                    location = location,
                    startMs = trimStart.toLong(),
                    endMs = if (trimEnd > 0f) trimEnd.toLong() else Long.MAX_VALUE
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            if (mediaType == MediaType.VIDEO && durationMs > 0 && trimEnd > 0f) {
                VideoTrimControls(
                    durationMs = durationMs,
                    start = trimStart,
                    end = trimEnd,
                    enabled = !isProcessing,
                    onRangeChange = { start, end ->
                        trimStart = start
                        trimEnd = end
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            } else if (mediaType == MediaType.PHOTO) {
                Text(
                    text = "Arrastra las esquinas o los bordes del marco para recortar la foto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDisabled,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            errorMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KadaiSecondaryButton(
                    text = "Repetir",
                    onClick = onRetake,
                    enabled = !isProcessing,
                    modifier = Modifier.weight(1f)
                )
                KadaiPrimaryButton(
                    text = when {
                        isProcessing -> "Preparando…"
                        mediaType == MediaType.PHOTO -> "Usar foto"
                        else -> "Usar vídeo"
                    },
                    onClick = {
                        if (mediaType == MediaType.PHOTO) {
                            onConfirmPhoto(crop)
                        } else {
                            val duration = durationMs.coerceAtLeast(0L)
                            onConfirmVideo(
                                trimStart.toLong(),
                                if (trimEnd > 0f) trimEnd.toLong() else duration,
                                duration
                            )
                        }
                    },
                    enabled = mediaType == MediaType.PHOTO || durationMs >= 0,
                    loading = isProcessing,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PhotoCropSection(
    location: String,
    crop: CropRect,
    onCropChange: (CropRect) -> Unit,
    loadPhotoPreview: suspend (String) -> Bitmap
) {
    var loadFailed by remember(location) { mutableStateOf(false) }
    val image by produceState<ImageBitmap?>(initialValue = null, location) {
        value = runCatching { loadPhotoPreview(location).asImageBitmap() }
            .onFailure { loadFailed = true }
            .getOrNull()
    }
    val loaded = image
    when {
        loaded != null -> PhotoCropEditor(image = loaded, crop = crop, onCropChange = onCropChange)
        loadFailed -> Text(
            text = "No se pudo abrir la foto. Vuelve a hacerla.",
            style = MaterialTheme.typography.bodyMedium,
            color = ErrorColor
        )
        else -> CircularProgressIndicator(color = PurpleSoft)
    }
}

private enum class CropHandle { NONE, MOVE, LEFT, TOP, RIGHT, BOTTOM, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

@Composable
private fun PhotoCropEditor(
    image: ImageBitmap,
    crop: CropRect,
    onCropChange: (CropRect) -> Unit
) {
    val currentCrop by rememberUpdatedState(crop)
    val currentOnCropChange by rememberUpdatedState(onCropChange)
    val handleColor = PurpleSoft

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val boxWidth = constraints.maxWidth.toFloat()
        val boxHeight = constraints.maxHeight.toFloat()
        val scale = min(boxWidth / image.width, boxHeight / image.height)
        val imageWidth = image.width * scale
        val imageHeight = image.height * scale
        val originX = (boxWidth - imageWidth) / 2f
        val originY = (boxHeight - imageHeight) / 2f

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "Foto capturada con el marco de recorte" }
                .pointerInput(imageWidth, imageHeight, originX, originY) {
                    val touchRadius = 28.dp.toPx()
                    var handle = CropHandle.NONE
                    detectDragGestures(
                        onDragStart = { position ->
                            handle = hitHandle(
                                position = position,
                                crop = currentCrop,
                                left = originX + currentCrop.left * imageWidth,
                                top = originY + currentCrop.top * imageHeight,
                                right = originX + currentCrop.right * imageWidth,
                                bottom = originY + currentCrop.bottom * imageHeight,
                                touchRadius = touchRadius
                            )
                        },
                        onDragEnd = { handle = CropHandle.NONE },
                        onDragCancel = { handle = CropHandle.NONE },
                        onDrag = { change, amount ->
                            if (handle != CropHandle.NONE) {
                                change.consume()
                                currentOnCropChange(
                                    currentCrop.dragged(handle, amount.x / imageWidth, amount.y / imageHeight)
                                )
                            }
                        }
                    )
                }
        ) {
            drawImage(
                image = image,
                dstOffset = IntOffset(originX.roundToInt(), originY.roundToInt()),
                dstSize = IntSize(imageWidth.roundToInt(), imageHeight.roundToInt())
            )

            val left = originX + crop.left * imageWidth
            val top = originY + crop.top * imageHeight
            val right = originX + crop.right * imageWidth
            val bottom = originY + crop.bottom * imageHeight
            val shade = Color.Black.copy(alpha = 0.6f)
            drawRect(shade, Offset(originX, originY), Size(imageWidth, top - originY))
            drawRect(shade, Offset(originX, bottom), Size(imageWidth, originY + imageHeight - bottom))
            drawRect(shade, Offset(originX, top), Size(left - originX, bottom - top))
            drawRect(shade, Offset(right, top), Size(originX + imageWidth - right, bottom - top))

            val thirds = Color.White.copy(alpha = 0.35f)
            val thin = 1.dp.toPx()
            for (step in 1..2) {
                val x = left + (right - left) * step / 3f
                val y = top + (bottom - top) * step / 3f
                drawLine(thirds, Offset(x, top), Offset(x, bottom), thin)
                drawLine(thirds, Offset(left, y), Offset(right, y), thin)
            }
            drawRect(Color.White, Offset(left, top), Size(right - left, bottom - top), style = Stroke(2.dp.toPx()))

            val arm = 20.dp.toPx()
            val thick = 4.dp.toPx()
            listOf(
                Triple(Offset(left, top), 1f, 1f),
                Triple(Offset(right, top), -1f, 1f),
                Triple(Offset(left, bottom), 1f, -1f),
                Triple(Offset(right, bottom), -1f, -1f)
            ).forEach { (corner, dirX, dirY) ->
                drawLine(handleColor, corner, Offset(corner.x + arm * dirX, corner.y), thick)
                drawLine(handleColor, corner, Offset(corner.x, corner.y + arm * dirY), thick)
            }
        }
    }
}

private fun hitHandle(
    position: Offset,
    crop: CropRect,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    touchRadius: Float
): CropHandle {
    fun near(a: Float, b: Float) = abs(a - b) <= touchRadius
    val withinX = position.x in (left - touchRadius)..(right + touchRadius)
    val withinY = position.y in (top - touchRadius)..(bottom + touchRadius)
    return when {
        near(position.x, left) && near(position.y, top) -> CropHandle.TOP_LEFT
        near(position.x, right) && near(position.y, top) -> CropHandle.TOP_RIGHT
        near(position.x, left) && near(position.y, bottom) -> CropHandle.BOTTOM_LEFT
        near(position.x, right) && near(position.y, bottom) -> CropHandle.BOTTOM_RIGHT
        near(position.x, left) && withinY -> CropHandle.LEFT
        near(position.x, right) && withinY -> CropHandle.RIGHT
        near(position.y, top) && withinX -> CropHandle.TOP
        near(position.y, bottom) && withinX -> CropHandle.BOTTOM
        position.x in left..right && position.y in top..bottom && !crop.isFull -> CropHandle.MOVE
        else -> CropHandle.NONE
    }
}

private fun CropRect.dragged(handle: CropHandle, dx: Float, dy: Float): CropRect {
    fun newLeft() = (left + dx).coerceIn(0f, right - MIN_CROP_FRACTION)
    fun newRight() = (right + dx).coerceIn(left + MIN_CROP_FRACTION, 1f)
    fun newTop() = (top + dy).coerceIn(0f, bottom - MIN_CROP_FRACTION)
    fun newBottom() = (bottom + dy).coerceIn(top + MIN_CROP_FRACTION, 1f)
    return when (handle) {
        CropHandle.NONE -> this
        CropHandle.MOVE -> {
            val movedLeft = (left + dx).coerceIn(0f, 1f - width)
            val movedTop = (top + dy).coerceIn(0f, 1f - height)
            CropRect(movedLeft, movedTop, movedLeft + width, movedTop + height)
        }
        CropHandle.LEFT -> copy(left = newLeft())
        CropHandle.RIGHT -> copy(right = newRight())
        CropHandle.TOP -> copy(top = newTop())
        CropHandle.BOTTOM -> copy(bottom = newBottom())
        CropHandle.TOP_LEFT -> copy(left = newLeft(), top = newTop())
        CropHandle.TOP_RIGHT -> copy(right = newRight(), top = newTop())
        CropHandle.BOTTOM_LEFT -> copy(left = newLeft(), bottom = newBottom())
        CropHandle.BOTTOM_RIGHT -> copy(right = newRight(), bottom = newBottom())
    }
}

private val CropRectSaver = listSaver<CropRect, Float>(
    save = { listOf(it.left, it.top, it.right, it.bottom) },
    restore = { CropRect(it[0], it[1], it[2], it[3]) }
)

/** Reproduce en bucle solo el tramo elegido; tocar el vídeo lo pausa o lo reanuda. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoTrimPlayer(location: String, startMs: Long, endMs: Long) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentStart by rememberUpdatedState(startMs)
    val currentEnd by rememberUpdatedState(endMs)
    var isPlaying by remember { mutableStateOf(true) }

    val player = remember(location) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(location))
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) player.seekTo(currentStart)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        player.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }
    // Al mover el inicio se salta a él para ver el fotograma elegido.
    LaunchedEffect(player, startMs) { player.seekTo(startMs) }
    LaunchedEffect(player) {
        while (isActive) {
            val position = player.currentPosition
            if (position >= currentEnd || position < currentStart - 250) player.seekTo(currentStart)
            delay(50)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { if (player.isPlaying) player.pause() else player.play() },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    contentDescription = "Vídeo capturado"
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (!isPlaying) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Reproducir",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(64.dp)
            )
        }
    }
}

@Composable
private fun VideoTrimControls(
    durationMs: Long,
    start: Float,
    end: Float,
    enabled: Boolean,
    onRangeChange: (Float, Float) -> Unit
) {
    val total = durationMs.toFloat()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Recortar vídeo",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${formatClock(start.toLong())} – ${formatClock(end.toLong())}",
                style = MaterialTheme.typography.labelLarge,
                color = PurpleSoft
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "· ${((end - start) / 1000f).roundToInt()} s",
                style = MaterialTheme.typography.labelLarge,
                color = TextDisabled
            )
        }
        RangeSlider(
            value = start..end,
            onValueChange = { range ->
                // Se respeta una duración mínima para no dejar un vídeo vacío.
                if (range.endInclusive - range.start >= min(MIN_TRIM_MS, total)) {
                    onRangeChange(range.start, range.endInclusive)
                }
            },
            valueRange = 0f..total,
            // Los extremos quedan junto al borde: sin esto, arrastrarlos activa el gesto
            // "atrás" del sistema y se descarta el vídeo.
            modifier = Modifier.systemGestureExclusion(),
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = PurpleSoft,
                activeTrackColor = PurpleSoft,
                inactiveTrackColor = Border
            )
        )
        Text(
            text = "Mueve los extremos para quedarte solo con el tramo que quieras enviar.",
            style = MaterialTheme.typography.labelSmall,
            color = TextDisabled
        )
    }
}
