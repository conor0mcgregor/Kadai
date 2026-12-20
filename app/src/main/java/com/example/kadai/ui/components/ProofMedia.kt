package com.example.kadai.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import com.example.kadai.domain.model.MediaType
import com.example.kadai.ui.theme.PurplePrimary
import com.example.kadai.ui.theme.SurfaceElevated
import com.example.kadai.ui.theme.TextMuted
import com.example.kadai.ui.theme.TextPrimary

private const val LOCAL_URI_PREFIX = "content://"
private const val FILE_URI_PREFIX = "file://"
private const val HTTP_PREFIX = "http"

/** `true` si [location] es un archivo que se puede cargar (URI local o URL de descarga). */
private fun isLoadable(location: String) =
    location.startsWith(LOCAL_URI_PREFIX) || location.startsWith(FILE_URI_PREFIX) ||
        location.startsWith(HTTP_PREFIX)

/**
 * Representación visual de una prueba.
 *
 * Las fotos se cargan con Coil. Los vídeos muestran su primer fotograma y, si [playable]
 * es `true` (detalle de la prueba), se reproducen con Media3. Si la ubicación aún no es
 * una URI cargable (datos de ejemplo) se muestra un marcador en lugar de una imagen rota.
 */
@Composable
fun ProofMedia(
    storagePath: String,
    mediaType: MediaType,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    playable: Boolean = false
) {
    val localImage = localDrawableId(storagePath)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        when {
            localImage != 0 -> Image(
                painter = painterResource(localImage),
                contentDescription = "Imagen de la prueba",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
            !isLoadable(storagePath) -> PlaceholderMedia(mediaType = mediaType, storagePath = storagePath)
            mediaType == MediaType.PHOTO -> AsyncImage(
                model = storagePath,
                contentDescription = "Fotografía de la prueba",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
            playable -> ProofVideoPlayer(url = storagePath, modifier = Modifier.fillMaxSize())
            else -> {
                val context = LocalContext.current
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(storagePath)
                        .decoderFactory(VideoFrameDecoder.Factory())
                        .build(),
                    contentDescription = "Fotograma del vídeo de la prueba",
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(
                    imageVector = Icons.Filled.PlayCircle,
                    contentDescription = "Vídeo",
                    tint = TextPrimary.copy(alpha = 0.9f),
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}

/** Reproductor de vídeo en bucle; se pausa cuando la pantalla deja de estar visible. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun ProofVideoPlayer(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }
    DisposableEffect(player, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = true
                setShowNextButton(false)
                setShowPreviousButton(false)
                contentDescription = "Vídeo de la prueba"
            }
        },
        modifier = modifier
    )
}

@Composable
private fun PlaceholderMedia(mediaType: MediaType, storagePath: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1E1B4B), PurplePrimary.copy(alpha = 0.55f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(20.dp)
        ) {
            Icon(
                imageVector = if (mediaType == MediaType.PHOTO) Icons.Outlined.Image
                else Icons.Outlined.Videocam,
                contentDescription = if (mediaType == MediaType.PHOTO) "Fotografía" else "Vídeo",
                tint = TextPrimary,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (mediaType == MediaType.PHOTO) "Fotografía de la prueba"
                else "Vídeo de la prueba",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = storagePath.substringAfterLast('/'),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Miniatura compacta de archivo para listas. */
@Composable
fun ProofThumbnail(
    storagePath: String,
    mediaType: MediaType,
    modifier: Modifier = Modifier
) {
    if (mediaType == MediaType.PHOTO && (isLoadable(storagePath) || localDrawableId(storagePath) != 0)) {
        ProofMedia(storagePath, mediaType, modifier = modifier.size(52.dp))
        return
    }
    Row(
        modifier = modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1E3A8A), Color(0xFF0F766E))
                )
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (mediaType == MediaType.PHOTO) Icons.Outlined.Image
            else Icons.Outlined.Videocam,
            contentDescription = if (mediaType == MediaType.PHOTO) "Fotografía" else "Vídeo",
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}
