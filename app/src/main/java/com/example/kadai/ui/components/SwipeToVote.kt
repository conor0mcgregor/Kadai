package com.example.kadai.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.ErrorColor
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurplePrimary
import com.example.kadai.ui.theme.Success
import com.example.kadai.ui.theme.SurfaceElevated
import com.example.kadai.ui.theme.TextDisabled
import com.example.kadai.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val KnobSize = 52.dp
private val TrackHeight = 60.dp
private val TrackInset = 4.dp

/** Fracción del recorrido a partir de la cual soltar cuenta como voto. */
private const val CommitThreshold = 0.55f

/**
 * Votación por deslizamiento: el tirador se arrastra a la derecha para aceptar la prueba y a la
 * izquierda para rechazarla. Sustituye a los botones de pulgar para que votar sea un gesto
 * deliberado y no un toque accidental mientras se hace scroll.
 *
 * Comportamiento del gesto:
 * - El tirador sigue al dedo 1:1 y resiste progresivamente al pasar del borde.
 * - Al soltar se proyecta la inercia: un lanzamiento corto pero rápido también cuenta.
 * - Al cruzar el umbral hay una vibración ligera; al confirmar, otra más marcada.
 * - Se puede agarrar en mitad de una animación sin saltos (parte del valor visible).
 * - Tocar la pista sin arrastrar hace un pequeño amago hacia ese lado para enseñar el gesto.
 * - Con TalkBack se vota con las acciones personalizadas, sin necesidad de deslizar.
 *
 * @param userVote `null` si el usuario no ha votado, `true` válida, `false` no válida.
 * @param enabled `false` cuando la votación está cerrada.
 * @param showHint hace un amago una sola vez al aparecer si aún no se ha votado.
 * @param onDragProgress progreso (-1..1) relativo a la posición de reposo, para que la pantalla
 * pueda acompañar el gesto (por ejemplo inclinando la foto).
 */
@Composable
fun SwipeToVote(
    positiveVotes: Int,
    negativeVotes: Int,
    userVote: Boolean?,
    enabled: Boolean,
    onVote: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showHint: Boolean = false,
    onDragProgress: ((Float) -> Unit)? = null
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    var trackWidthPx by remember { mutableIntStateOf(0) }
    val knobPx = with(density) { KnobSize.toPx() }
    val insetPx = with(density) { TrackInset.toPx() }
    val maxOffset = ((trackWidthPx - knobPx) / 2f - insetPx).coerceAtLeast(0f)
    val threshold = maxOffset * CommitThreshold

    val offset = remember { Animatable(0f) }
    var rawDrag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var armedSide by remember { mutableIntStateOf(0) }
    var placed by remember { mutableStateOf(false) }

    // Voto optimista: el tirador se queda en su lado mientras el repositorio confirma.
    var pendingVote by remember { mutableStateOf<Boolean?>(null) }
    val restingVote = pendingVote ?: userVote
    fun restingOffset(vote: Boolean?): Float = when (vote) {
        true -> maxOffset
        false -> -maxOffset
        null -> 0f
    }

    val currentOnVote by rememberUpdatedState(onVote)
    val currentUserVote by rememberUpdatedState(userVote)
    val currentResting by rememberUpdatedState(restingOffset(restingVote))
    val currentOnProgress by rememberUpdatedState(onDragProgress)

    LaunchedEffect(userVote) { pendingVote = null }
    LaunchedEffect(pendingVote) {
        // Si el voto no llega a confirmarse (error de red), el tirador vuelve a su sitio.
        if (pendingVote != null) {
            delay(4_000L)
            pendingVote = null
        }
    }
    LaunchedEffect(restingVote, maxOffset) {
        if (maxOffset <= 0f || dragging) return@LaunchedEffect
        val target = restingOffset(restingVote)
        if (!placed) {
            offset.snapTo(target)
            placed = true
        } else {
            offset.animateTo(target, KadaiMotion.standard())
        }
    }
    LaunchedEffect(maxOffset) {
        if (maxOffset <= 0f) return@LaunchedEffect
        snapshotFlow { ((offset.value - currentResting) / maxOffset).coerceIn(-1f, 1f) }
            .collect { progress -> currentOnProgress?.invoke(progress) }
    }

    fun nudge(direction: Float) {
        if (!enabled || dragging || maxOffset <= 0f) return
        scope.launch {
            val base = currentResting
            val amount = with(density) { 18.dp.toPx() } * direction
            offset.animateTo(base + amount, KadaiMotion.press())
            offset.animateTo(base, KadaiMotion.momentum())
        }
    }

    LaunchedEffect(showHint, enabled, maxOffset) {
        if (!showHint || !enabled || reducedMotion || maxOffset <= 0f || userVote != null) {
            return@LaunchedEffect
        }
        delay(900L)
        nudge(1f)
        delay(450L)
        nudge(-1f)
    }

    fun bounded(raw: Float): Float {
        if (abs(raw) <= maxOffset) return raw
        val sign = if (raw < 0f) -1f else 1f
        return sign * (maxOffset + KadaiMotion.rubberBand(abs(raw) - maxOffset, maxOffset))
    }

    val dragState = rememberDraggableState { delta ->
        rawDrag += delta
        val position = bounded(rawDrag)
        scope.launch { offset.snapTo(position) }
        // Vibración ligera solo al entrar en una zona de decisión, no en cada píxel.
        val side = sideOf(position, threshold)
        if (side != armedSide) {
            armedSide = side
            if (side != 0) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun settle(velocity: Float) {
        dragging = false
        scope.launch {
            val projected = offset.value + KadaiMotion.project(velocity)
            val decision = when {
                projected >= threshold -> true
                projected <= -threshold -> false
                else -> null
            }
            if (decision == null) {
                offset.animateTo(currentResting, KadaiMotion.standard(), initialVelocity = velocity)
                return@launch
            }
            if (decision != currentUserVote) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                pendingVote = decision
                currentOnVote(decision)
            }
            val target = if (decision) maxOffset else -maxOffset
            offset.animateTo(target, KadaiMotion.momentum(), initialVelocity = velocity)
        }
    }

    val progress by remember(maxOffset) {
        derivedStateOf { if (maxOffset > 0f) (offset.value / maxOffset).coerceIn(-1f, 1f) else 0f }
    }
    val knobVote by remember(maxOffset) {
        derivedStateOf {
            when {
                maxOffset <= 0f -> null
                offset.value >= threshold -> true
                offset.value <= -threshold -> false
                else -> null
            }
        }
    }
    val knobScale by animateFloatAsState(
        targetValue = if (dragging) 1.08f else 1f,
        animationSpec = KadaiMotion.press(),
        label = "knob_scale"
    )

    val stateText = when (restingVote) {
        true -> "Tu voto: válida"
        false -> "Tu voto: no válida"
        null -> "Sin votar"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TrackHeight)
                .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
                .clip(RoundedCornerShape(50))
                .background(SurfaceElevated)
                .border(1.dp, Border, RoundedCornerShape(50))
                .onSizeChanged { trackWidthPx = it.width }
                .drawBehind {
                    // Relleno que crece desde el centro hacia el tirador con el color de la decisión.
                    val p = progress
                    if (p == 0f) return@drawBehind
                    val color = if (p > 0f) Success else ErrorColor
                    val centerX = size.width / 2f
                    val knobCenter = centerX + offset.value
                    val left = minOf(centerX, knobCenter) - if (p < 0f) knobPx / 2f else 0f
                    val right = maxOf(centerX, knobCenter) + if (p > 0f) knobPx / 2f else 0f
                    drawRoundRect(
                        color = color.copy(alpha = 0.10f + 0.22f * abs(p)),
                        topLeft = Offset(left.coerceAtLeast(0f), 0f),
                        size = Size((right - left).coerceAtMost(size.width), size.height),
                        cornerRadius = CornerRadius(size.height / 2f)
                    )
                }
                .clearAndSetSemantics {
                    contentDescription = "Votar la prueba. Desliza a la derecha para aceptarla " +
                        "o a la izquierda para rechazarla."
                    stateDescription = stateText
                    if (enabled) {
                        customActions = listOf(
                            CustomAccessibilityAction("Votar válida") { onVote(true); true },
                            CustomAccessibilityAction("Votar no válida") { onVote(false); true }
                        )
                    } else {
                        disabled()
                    }
                }
                .pointerInput(enabled, maxOffset) {
                    detectTapGestures { position ->
                        nudge(if (position.x > size.width / 2f) 1f else -1f)
                    }
                }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled && maxOffset > 0f,
                    onDragStarted = {
                        // Se agarra el tirador donde está ahora mismo, aunque esté animándose.
                        offset.stop()
                        rawDrag = offset.value
                        armedSide = sideOf(offset.value, threshold)
                        dragging = true
                    },
                    onDragStopped = { velocity -> settle(velocity) }
                ),
            contentAlignment = Alignment.Center
        ) {
            SideLabel(
                text = "No válida",
                icon = Icons.Outlined.Close,
                accent = ErrorColor,
                emphasis = { (-progress).coerceIn(0f, 1f) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 20.dp)
            )
            SideLabel(
                text = "Válida",
                icon = Icons.Outlined.Check,
                accent = Success,
                emphasis = { progress.coerceIn(0f, 1f) },
                iconFirst = false,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 20.dp)
            )

            FillLabel(
                text = "Válida",
                color = Success,
                direction = 1f,
                offset = { offset.value },
                maxOffset = maxOffset,
                knobPx = knobPx
            )
            FillLabel(
                text = "No válida",
                color = ErrorColor,
                direction = -1f,
                offset = { offset.value },
                maxOffset = maxOffset,
                knobPx = knobPx
            )

            Box(
                modifier = Modifier
                    .offset { IntOffset(offset.value.roundToInt(), 0) }
                    .size(KnobSize)
                    .graphicsLayer {
                        scaleX = knobScale
                        scaleY = knobScale
                        shadowElevation = if (dragging) 10.dp.toPx() else 4.dp.toPx()
                        shape = CircleShape
                        clip = true
                    }
                    .drawBehind {
                        val p = progress
                        val tint = when {
                            p > 0f -> lerp(Color.White, Success, abs(p))
                            p < 0f -> lerp(Color.White, ErrorColor, abs(p))
                            else -> Color.White
                        }
                        drawCircle(tint)
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = if (!enabled && knobVote == null) KnobIcon.Locked else when (knobVote) {
                        true -> KnobIcon.Accept
                        false -> KnobIcon.Reject
                        null -> KnobIcon.Idle
                    },
                    transitionSpec = {
                        (scaleIn(KadaiMotion.momentum(), initialScale = 0.6f) + fadeIn(tween(120))) togetherWith
                            (scaleOut(tween(100), targetScale = 0.6f) + fadeOut(tween(100)))
                    },
                    label = "knob_icon"
                ) { icon ->
                    Icon(
                        imageVector = icon.vector,
                        contentDescription = null,
                        tint = if (icon == KnobIcon.Idle || icon == KnobIcon.Locked) PurplePrimary else Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = when {
                !enabled -> "La votación está cerrada."
                restingVote == null -> "Desliza a la derecha para aceptar o a la izquierda para rechazar."
                else -> "$stateText. Desliza al otro lado para cambiarlo."
            },
            style = MaterialTheme.typography.labelSmall,
            color = TextDisabled
        )

        Spacer(modifier = Modifier.height(12.dp))

        VoteTally(positive = positiveVotes, negative = negativeVotes)
    }
}

private fun sideOf(position: Float, threshold: Float): Int = when {
    threshold <= 0f -> 0
    position >= threshold -> 1
    position <= -threshold -> -1
    else -> 0
}

private enum class KnobIcon(val vector: ImageVector) {
    Idle(Icons.Outlined.SwapHoriz),
    Accept(Icons.Outlined.Check),
    Reject(Icons.Outlined.Close),
    Locked(Icons.Outlined.Lock)
}

/** Etiqueta lateral que se ilumina con el color de su decisión según se acerca el tirador. */
@Composable
private fun SideLabel(
    text: String,
    icon: ImageVector,
    accent: Color,
    emphasis: () -> Float,
    modifier: Modifier = Modifier,
    iconFirst: Boolean = true
) {
    Row(
        modifier = modifier.graphicsLayer {
            val e = emphasis()
            scaleX = 1f + 0.08f * e
            scaleY = 1f + 0.08f * e
            // Se ilumina al acercarse el tirador y se retira antes de quedar tapada por él.
            alpha = 1f - ((e - 0.35f) / 0.25f).coerceIn(0f, 1f)
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        val labelIcon: @Composable () -> Unit = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = lerp(TextMuted, accent, emphasis()),
                modifier = Modifier.size(16.dp)
            )
        }
        if (iconFirst) labelIcon()
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = lerp(TextMuted, accent, emphasis())
        )
        if (!iconFirst) labelIcon()
    }
}

/**
 * Nombre de la decisión centrado en el relleno de color, entre el centro de la pista y el
 * tirador. Sustituye a la etiqueta lateral cuando el tirador la tapa.
 */
@Composable
private fun FillLabel(
    text: String,
    color: Color,
    direction: Float,
    offset: () -> Float,
    maxOffset: Float,
    knobPx: Float
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = color,
        modifier = Modifier.graphicsLayer {
            val value = offset()
            val directed = if (maxOffset > 0f) (value * direction / maxOffset) else 0f
            alpha = ((directed - 0.55f) / 0.35f).coerceIn(0f, 1f)
            // Punto medio entre el centro de la pista y el borde interior del tirador.
            translationX = (value - direction * knobPx / 2f) / 2f
        }
    )
}

/** Recuento de votos como una barra dividida, que se reparte con suavidad al cambiar. */
@Composable
fun VoteTally(positive: Int, negative: Int, modifier: Modifier = Modifier) {
    val total = positive + negative
    val fraction by animateFloatAsState(
        targetValue = if (total == 0) 0.5f else positive.toFloat() / total,
        animationSpec = KadaiMotion.standard(),
        label = "tally"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = "$positive votos a favor y $negative en contra"
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (total == 0) "Aún no hay votos" else "$positive a favor",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (total == 0) TextDisabled else Success
            )
            if (total > 0) {
                Text(
                    text = "$negative en contra",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ErrorColor
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
        ) {
            if (total == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Border)
                )
            } else {
                if (fraction > 0.001f) {
                    Box(
                        modifier = Modifier
                            .weight(fraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(Success)
                    )
                }
                if (fraction > 0.001f && fraction < 0.999f) Spacer(modifier = Modifier.width(3.dp))
                if (fraction < 0.999f) {
                    Box(
                        modifier = Modifier
                            .weight(1f - fraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(ErrorColor)
                    )
                }
            }
        }
    }
}

/**
 * Capa para poner encima de la prueba mientras se desliza el voto: tiñe la imagen con el color
 * de la decisión y muestra un sello que crece con el gesto, anticipando el resultado.
 * Debe colocarse dentro de un `Box` del mismo tamaño que la imagen.
 */
@Composable
fun VoteStampOverlay(progress: () -> Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(RoundedCornerShape(20.dp))
            .drawBehind {
                val p = progress()
                if (p == 0f) return@drawBehind
                val color = if (p > 0f) Success else ErrorColor
                drawRect(color.copy(alpha = 0.22f * abs(p)))
            }
            .padding(22.dp)
    ) {
        Stamp(
            text = "VÁLIDA",
            color = Success,
            rotation = -12f,
            visibility = { stampVisibility(progress()) },
            modifier = Modifier.align(Alignment.TopStart)
        )
        Stamp(
            text = "NO VÁLIDA",
            color = ErrorColor,
            rotation = 12f,
            visibility = { stampVisibility(-progress()) },
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
}

private fun stampVisibility(directedProgress: Float): Float =
    ((directedProgress - 0.15f) / 0.6f).coerceIn(0f, 1f)

@Composable
private fun Stamp(
    text: String,
    color: Color,
    rotation: Float,
    visibility: () -> Float,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp
        ),
        color = color,
        modifier = modifier
            .graphicsLayer {
                val v = visibility()
                alpha = v
                rotationZ = rotation
                val scale = 1.25f - 0.25f * v
                scaleX = scale
                scaleY = scale
            }
            .border(3.dp, color, RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun SwipeToVotePreview() {
    KadaiTheme {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            SwipeToVote(positiveVotes = 0, negativeVotes = 0, userVote = null, enabled = true, onVote = {})
            SwipeToVote(positiveVotes = 3, negativeVotes = 1, userVote = true, enabled = true, onVote = {})
            SwipeToVote(positiveVotes = 1, negativeVotes = 2, userVote = null, enabled = false, onVote = {})
        }
    }
}
