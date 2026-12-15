package com.example.kadai.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.camera.view.video.AudioConfig
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.usecase.MAX_VIDEO_BYTES
import com.example.kadai.domain.usecase.MAX_VIDEO_DURATION_MS
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextPrimary
import java.io.File

/** Margen bajo el límite de Storage: el MP4 aún añade sus índices al cerrarse. */
private const val VIDEO_SIZE_MARGIN_BYTES = 2L * 1024 * 1024

/**
 * Cámara de la app para hacer las pruebas de los retos (CameraX).
 *
 * Es la única vía para obtener una prueba: no existe selector de galería. Empieza con la
 * cámara frontal, limita los vídeos a 30 segundos (D-08) y entrega el archivo capturado en
 * [onCaptured] para revisarlo y recortarlo antes de enviarlo.
 */
@Composable
fun ProofCamera(
    mediaType: MediaType,
    onMediaTypeChange: (MediaType) -> Unit,
    newCaptureFile: (MediaType) -> File,
    onCaptured: (File, MediaType) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCamera by remember { mutableStateOf(context.isGranted(Manifest.permission.CAMERA)) }
    var hasMicrophone by remember { mutableStateOf(context.isGranted(Manifest.permission.RECORD_AUDIO)) }
    var cameraAsked by rememberSaveable { mutableStateOf(false) }
    var microphoneAsked by rememberSaveable { mutableStateOf(false) }

    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCamera = granted }
    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasMicrophone = granted }

    LaunchedEffect(Unit) {
        if (!hasCamera && !cameraAsked) {
            cameraAsked = true
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }
    LaunchedEffect(mediaType, hasCamera) {
        if (hasCamera && mediaType == MediaType.VIDEO && !hasMicrophone && !microphoneAsked) {
            microphoneAsked = true
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    // El permiso puede concederse desde Ajustes: se vuelve a comprobar al regresar a la app.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCamera = context.isGranted(Manifest.permission.CAMERA)
                hasMicrophone = context.isGranted(Manifest.permission.RECORD_AUDIO)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCamera) {
            CameraContent(
                mediaType = mediaType,
                hasMicrophone = hasMicrophone,
                onMediaTypeChange = onMediaTypeChange,
                newCaptureFile = newCaptureFile,
                onCaptured = onCaptured,
                onClose = onClose
            )
        } else {
            CameraPermissionRequest(
                onRequest = { cameraPermission.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    )
                },
                onClose = onClose
            )
        }
    }
}

@SuppressLint("MissingPermission") // El audio solo se activa si RECORD_AUDIO está concedido.
@Composable
private fun CameraContent(
    mediaType: MediaType,
    hasMicrophone: Boolean,
    onMediaTypeChange: (MediaType) -> Unit,
    newCaptureFile: (MediaType) -> File,
    onCaptured: (File, MediaType) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val currentOnCaptured by rememberUpdatedState(onCaptured)

    var useFrontCamera by rememberSaveable { mutableStateOf(true) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var recordedMs by remember { mutableLongStateOf(0L) }
    var isTakingPhoto by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    // Si la pantalla se cierra a mitad de grabación, el archivo resultante se descarta.
    val disposed = remember { booleanArrayOf(false) }

    val controller = remember {
        LifecycleCameraController(context).apply {
            // 720p mantiene 30 s de vídeo por debajo de los 50 MB que admite Storage.
            videoCaptureQualitySelector = QualitySelector.from(
                Quality.HD,
                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
            )
        }
    }

    LaunchedEffect(mediaType) {
        controller.setEnabledUseCases(
            if (mediaType == MediaType.PHOTO) CameraController.IMAGE_CAPTURE
            else CameraController.VIDEO_CAPTURE
        )
    }
    LaunchedEffect(useFrontCamera) {
        val wanted = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        controller.initializationFuture.addListener({
            val available = runCatching { controller.hasCamera(wanted) }.getOrDefault(false)
            if (available) {
                controller.cameraSelector = wanted
            } else {
                val other = if (useFrontCamera) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                if (runCatching { controller.hasCamera(other) }.getOrDefault(false)) {
                    controller.cameraSelector = other
                    useFrontCamera = !useFrontCamera
                }
            }
        }, mainExecutor)
    }
    DisposableEffect(lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        onDispose {
            disposed[0] = true
            recording?.close()
            controller.unbind()
        }
    }

    fun takePhoto() {
        if (isTakingPhoto) return
        isTakingPhoto = true
        errorMessage = null
        val file = newCaptureFile(MediaType.PHOTO)
        controller.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    isTakingPhoto = false
                    if (disposed[0]) file.delete() else currentOnCaptured(file, MediaType.PHOTO)
                }

                override fun onError(exception: ImageCaptureException) {
                    isTakingPhoto = false
                    file.delete()
                    errorMessage = "No se pudo hacer la foto. Inténtalo de nuevo."
                }
            }
        )
    }

    fun toggleRecording() {
        recording?.let {
            it.stop()
            return
        }
        errorMessage = null
        recordedMs = 0L
        val file = newCaptureFile(MediaType.VIDEO)
        val options = FileOutputOptions.Builder(file)
            .setDurationLimitMillis(MAX_VIDEO_DURATION_MS)
            .setFileSizeLimit(MAX_VIDEO_BYTES - VIDEO_SIZE_MARGIN_BYTES)
            .build()
        recording = controller.startRecording(
            options,
            if (hasMicrophone) AudioConfig.create(true) else AudioConfig.AUDIO_DISABLED,
            mainExecutor
        ) { event ->
            when (event) {
                is VideoRecordEvent.Status ->
                    recordedMs = event.recordingStats.recordedDurationNanos / 1_000_000
                is VideoRecordEvent.Finalize -> {
                    recording = null
                    // Alcanzar el límite de duración o tamaño cierra el vídeo correctamente.
                    val usable = !event.hasError() ||
                        event.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
                        event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED
                    when {
                        disposed[0] -> file.delete()
                        usable && file.length() > 0L -> currentOnCaptured(file, MediaType.VIDEO)
                        else -> {
                            file.delete()
                            errorMessage = if (event.error == VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA) {
                                "La grabación ha sido demasiado corta."
                            } else {
                                "No se pudo grabar el vídeo. Inténtalo de nuevo."
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    val isRecording = recording != null

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { viewContext ->
                PreviewView(viewContext).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    this.controller = controller
                    contentDescription = "Vista previa de la cámara"
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CameraRoundButton(
                icon = Icons.Outlined.Close,
                contentDescription = "Cerrar cámara",
                enabled = !isRecording,
                onClick = onClose
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (mediaType == MediaType.VIDEO) {
                    RecordingTimer(recordedMs = recordedMs, isRecording = isRecording)
                }
            }
            CameraRoundButton(
                icon = Icons.Outlined.Cameraswitch,
                contentDescription = "Cambiar de cámara",
                enabled = !isRecording && !isTakingPhoto,
                onClick = { useFrontCamera = !useFrontCamera }
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.35f))
                .navigationBarsPadding()
                .padding(top = 14.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            errorMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }
            if (mediaType == MediaType.VIDEO && !hasMicrophone) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MicOff,
                        contentDescription = null,
                        tint = TextDisabled,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sin permiso de micrófono: el vídeo se grabará sin sonido",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextDisabled
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CameraModeChip(
                    label = "Foto",
                    selected = mediaType == MediaType.PHOTO,
                    enabled = !isRecording && !isTakingPhoto,
                    onClick = { onMediaTypeChange(MediaType.PHOTO) }
                )
                CameraModeChip(
                    label = "Vídeo",
                    selected = mediaType == MediaType.VIDEO,
                    enabled = !isRecording && !isTakingPhoto,
                    onClick = { onMediaTypeChange(MediaType.VIDEO) }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            ShutterButton(
                mediaType = mediaType,
                isRecording = isRecording,
                progress = (recordedMs.toFloat() / MAX_VIDEO_DURATION_MS).coerceIn(0f, 1f),
                enabled = !isTakingPhoto,
                onClick = { if (mediaType == MediaType.PHOTO) takePhoto() else toggleRecording() }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = when {
                    mediaType == MediaType.PHOTO -> "Toca para hacer la foto"
                    isRecording -> "Toca para terminar"
                    else -> "Toca para grabar · máximo 30 segundos"
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun CameraPermissionRequest(
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            CameraRoundButton(icon = Icons.Outlined.Close, contentDescription = "Cerrar cámara", onClick = onClose)
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.CameraAlt,
                contentDescription = null,
                tint = PurpleSoft,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Necesitamos la cámara",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Las pruebas de los retos se hacen en el momento con la cámara de KADAI. " +
                    "No se pueden subir fotos ni vídeos de la galería.",
                style = MaterialTheme.typography.bodySmall,
                color = TextDisabled,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            KadaiPrimaryButton(text = "Permitir la cámara", onClick = onRequest)
            Spacer(modifier = Modifier.height(10.dp))
            KadaiSecondaryButton(text = "Abrir ajustes", onClick = onOpenSettings)
        }
    }
}

@Composable
private fun CameraRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun CameraModeChip(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) Color.Black else Color.White.copy(alpha = if (enabled) 0.9f else 0.4f),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color.White else Color.Black.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp)
    )
}

@Composable
private fun RecordingTimer(recordedMs: Long, isRecording: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (isRecording) ErrorColor else Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = "${formatClock(recordedMs)} / ${formatClock(MAX_VIDEO_DURATION_MS)}",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White
        )
    }
}

@Composable
private fun ShutterButton(
    mediaType: MediaType,
    isRecording: Boolean,
    progress: Float,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val innerScale by animateFloatAsState(if (isRecording) 0.45f else 1f, label = "shutter")
    val description = when {
        mediaType == MediaType.PHOTO -> "Hacer foto"
        isRecording -> "Detener grabación"
        else -> "Empezar a grabar"
    }
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            drawCircle(color = Color.White, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            if (isRecording) {
                drawArc(
                    color = ErrorColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(stroke)
                )
            }
        }
        val innerColor = if (mediaType == MediaType.PHOTO) Color.White else ErrorColor
        Box(
            modifier = Modifier
                .size(60.dp * innerScale)
                .clip(if (isRecording) RoundedCornerShape(8.dp) else CircleShape)
                .background(if (enabled) innerColor else innerColor.copy(alpha = 0.5f))
        )
    }
}

internal fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

private fun Context.isGranted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
