package com.example.kadai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.kadai.domain.model.MediaType
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.SurfaceElevated
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextPrimary

/** Prueba lista para enviar: capturada con la cámara de la app y ya revisada. */
data class PickedMedia(
    val location: String,
    val mediaType: MediaType,
    val displayName: String,
    val sizeBytes: Long? = null,
    val durationMs: Long? = null
)

/**
 * Bloque de la prueba en el formulario de entrega.
 *
 * Las pruebas de los retos solo se pueden hacer en el momento: este componente no abre la
 * galería, sino la cámara de la app ([ProofCamera]) en modo foto o vídeo. Cuando ya hay una
 * prueba, la muestra y permite repetirla o quitarla.
 */
@Composable
fun ProofPicker(
    pickedMedia: PickedMedia?,
    onOpenCamera: (MediaType) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (pickedMedia == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CaptureOption(
                    label = "Hacer foto",
                    icon = Icons.Outlined.CameraAlt,
                    enabled = enabled,
                    onClick = { onOpenCamera(MediaType.PHOTO) },
                    modifier = Modifier.weight(1f)
                )
                CaptureOption(
                    label = "Grabar vídeo",
                    icon = Icons.Outlined.Videocam,
                    enabled = enabled,
                    onClick = { onOpenCamera(MediaType.VIDEO) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "La prueba se hace ahora con la cámara de KADAI: no se admiten fotos ni vídeos de la galería.",
                style = MaterialTheme.typography.bodySmall,
                color = TextDisabled
            )
        } else {
            Box(modifier = Modifier.fillMaxWidth()) {
                ProofMedia(
                    storagePath = pickedMedia.location,
                    mediaType = pickedMedia.mediaType,
                    playable = pickedMedia.mediaType == MediaType.VIDEO,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                )
                if (enabled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        IconButton(onClick = onClear) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Quitar prueba",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (pickedMedia.mediaType == MediaType.PHOTO) "Foto lista para enviar"
                    else "Vídeo listo para enviar",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDisabled,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { onOpenCamera(pickedMedia.mediaType) },
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Replay,
                        contentDescription = null,
                        tint = PurpleSoft,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Repetir", color = PurpleSoft)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Foto hasta 10 MB · vídeo hasta 50 MB y 30 segundos",
            style = MaterialTheme.typography.labelSmall,
            color = TextDisabled
        )
    }
}

@Composable
private fun CaptureOption(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(150.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceElevated)
            .border(1.dp, Border, RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) PurpleSoft else TextDisabled,
            modifier = Modifier.size(34.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (enabled) TextPrimary else TextDisabled
        )
    }
}
