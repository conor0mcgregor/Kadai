package com.example.kadai.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurplePrimary
import com.example.kadai.ui.theme.Success

private val HeroShape = RoundedCornerShape(28.dp)
private val CountdownPattern = Regex("""\d{2}:\d{2}:\d{2}""")

/**
 * Tarjeta protagonista del reto diario (extraída de Home, tarea C-10).
 *
 * Toda la tarjeta es un bloque de color: es lo más importante del día y debe leerse como tal.
 * La cuenta atrás se separa en horas, minutos y segundos y cada dígito cambia con un pequeño
 * desplazamiento vertical, como un marcador.
 *
 * @param alreadySubmitted muestra el estado de participación del usuario.
 * @param isOpen `false` cuando el periodo ya se ha cerrado.
 * @param participation fracción (0..1) de miembros que ya han participado, o `null` si no aplica.
 */
@Composable
fun ChallengeCard(
    title: String,
    description: String,
    timeRemaining: String,
    participantsText: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    alreadySubmitted: Boolean = false,
    isOpen: Boolean = true,
    category: String? = null,
    actionLabel: String? = null,
    participation: Float? = null
) {
    val resolvedAction = actionLabel ?: when {
        !isOpen -> "Reto cerrado"
        alreadySubmitted -> "Prueba enviada · Ver"
        else -> "Subir mi prueba"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .background(
                Brush.linearGradient(
                    colors = if (isOpen) {
                        listOf(Color(0xFF4C1D95), Color(0xFF6D28D9), Color(0xFF9333EA))
                    } else {
                        listOf(Color(0xFF26222F), Color(0xFF2E2A3A))
                    },
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
            .heroGlow(isOpen)
            .oneTimeSheen()
            .border(1.dp, Color.White.copy(alpha = 0.12f), HeroShape)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "✦  ${(category?.takeIf { it.isNotBlank() } ?: "Reto global").uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                )
                if (isOpen) LiveBadge()
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 27.sp,
                    lineHeight = 31.sp,
                    letterSpacing = (-0.6).sp
                ),
                color = Color.White
            )
            if (description.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Countdown(timeRemaining = timeRemaining, isOpen = isOpen)

            Spacer(modifier = Modifier.height(20.dp))

            ParticipationRow(text = participantsText, fraction = participation)

            Spacer(modifier = Modifier.height(18.dp))

            HeroAction(
                text = resolvedAction,
                isOpen = isOpen,
                alreadySubmitted = alreadySubmitted,
                onClick = onActionClick
            )
        }
    }
}

/** Luces difusas que dan profundidad al degradado sin moverse (evita bucles lentos que marean). */
private fun Modifier.heroGlow(isOpen: Boolean): Modifier = if (!isOpen) this else drawBehind {
    val topRight = Offset(size.width * 0.95f, 0f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF0ABFC).copy(alpha = 0.32f), Color.Transparent),
            center = topRight,
            radius = size.width * 0.7f
        ),
        radius = size.width * 0.7f,
        center = topRight
    )
    val bottomLeft = Offset(0f, size.height)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF312E81).copy(alpha = 0.55f), Color.Transparent),
            center = bottomLeft,
            radius = size.width * 0.8f
        ),
        radius = size.width * 0.8f,
        center = bottomLeft
    )
}

/** Un único destello que cruza la tarjeta al aparecer: llama la atención una vez y desaparece. */
@Composable
private fun Modifier.oneTimeSheen(): Modifier {
    val reducedMotion = rememberReducedMotion()
    val sweep = remember { Animatable(-0.4f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            sweep.snapTo(1.4f)
        } else {
            sweep.animateTo(
                targetValue = 1.4f,
                animationSpec = tween(durationMillis = 1_400, delayMillis = 350, easing = FastOutSlowInEasing)
            )
        }
    }
    return drawWithContent {
        drawContent()
        val x = size.width * sweep.value
        if (sweep.value < 1.4f) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
                    start = Offset(x - size.width * 0.3f, 0f),
                    end = Offset(x + size.width * 0.3f, size.height * 0.4f)
                )
            )
        }
    }
}

@Composable
private fun LiveBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.22f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PulsingDot(color = Color(0xFF4ADE80), size = 7)
        Text(
            text = "EN VIVO",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = Color.White
        )
    }
}

@Composable
private fun Countdown(timeRemaining: String, isOpen: Boolean) {
    val segments = if (isOpen && CountdownPattern.matches(timeRemaining)) {
        timeRemaining.split(":")
    } else {
        null
    }

    Column(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = if (segments != null) {
                "Tiempo restante: ${segments[0]} horas, ${segments[1]} minutos"
            } else {
                timeRemaining
            }
        }
    ) {
        Text(
            text = if (isOpen) "SE CIERRA EN" else "ESTADO",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            ),
            color = Color.White.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (segments == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeRemaining,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CountdownSegment(value = segments[0], unit = "h")
                CountdownSeparator()
                CountdownSegment(value = segments[1], unit = "min")
                CountdownSeparator()
                CountdownSegment(value = segments[2], unit = "s")
            }
        }
    }
}

@Composable
private fun CountdownSegment(value: String, unit: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.24f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        value.forEach { digit -> RollingDigit(digit) }
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = unit,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }
}

/** Cada dígito entra desde abajo y sale hacia arriba: la cuenta atrás se siente viva sin distraer. */
@Composable
private fun RollingDigit(digit: Char) {
    val reducedMotion = rememberReducedMotion()
    AnimatedContent(
        targetState = digit,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(120)) togetherWith fadeOut(tween(120))
            } else {
                (slideInVertically(KadaiMotion.standard()) { it / 2 } + fadeIn(tween(180))) togetherWith
                    (slideOutVertically(KadaiMotion.standard()) { -it / 2 } + fadeOut(tween(120)))
            }
        },
        label = "countdown_digit"
    ) { value ->
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                letterSpacing = 0.sp
            ),
            color = Color.White
        )
    }
}

@Composable
private fun CountdownSeparator() {
    Text(
        text = ":",
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White.copy(alpha = 0.4f),
        modifier = Modifier.padding(horizontal = 5.dp)
    )
}

@Composable
private fun ParticipationRow(text: String, fraction: Float?) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Group,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.85f)
            )
        }
        if (fraction != null) {
            Spacer(modifier = Modifier.height(8.dp))
            val animated by animateFloatAsState(
                targetValue = fraction.coerceIn(0f, 1f),
                animationSpec = KadaiMotion.standard(),
                label = "participation"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animated)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(listOf(Color(0xFFF0ABFC), Color.White))
                        )
                )
            }
        }
    }
}

@Composable
private fun HeroAction(
    text: String,
    isOpen: Boolean,
    alreadySubmitted: Boolean,
    onClick: () -> Unit
) {
    val container = when {
        !isOpen -> Color.White.copy(alpha = 0.08f)
        alreadySubmitted -> Success.copy(alpha = 0.22f)
        else -> Color.White
    }
    val content = when {
        !isOpen -> Color.White.copy(alpha = 0.45f)
        alreadySubmitted -> Color(0xFFBBF7D0)
        else -> PurplePrimary
    }

    Row(
        modifier = Modifier
            .pressable(enabled = isOpen, shape = RoundedCornerShape(18.dp), onClick = onClick)
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(container)
            .then(
                if (alreadySubmitted) {
                    Modifier.border(1.dp, Success.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (alreadySubmitted) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            ),
            color = content
        )
        if (isOpen && !alreadySubmitted) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun ChallengeCardPreview() {
    KadaiTheme {
        ChallengeCard(
            title = "Grita en medio de la calle",
            description = "Sube un vídeo gritando en medio de la calle. Cuanto antes lo hagas, más puntos te llevas.",
            timeRemaining = "07:42:18",
            participantsText = "3 de 5 han participado",
            onActionClick = {},
            category = "Atrevido",
            participation = 0.6f,
            modifier = Modifier.padding(20.dp)
        )
    }
}
