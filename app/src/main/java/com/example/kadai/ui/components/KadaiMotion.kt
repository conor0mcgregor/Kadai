package com.example.kadai.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import kotlin.math.PI
import kotlin.math.abs

/**
 * Lenguaje de movimiento de KADAI.
 *
 * Los muelles se definen con dos parámetros fáciles de razonar: amortiguación (1 = sin rebote)
 * y respuesta (segundos que tarda en llegar al destino). Compose usa rigidez, así que se convierte
 * con `stiffness = (2π / respuesta)²` para masa 1.
 */
object KadaiMotion {

    private fun stiffnessFor(responseSeconds: Float): Float =
        ((2 * PI / responseSeconds) * (2 * PI / responseSeconds)).toFloat()

    /** Movimiento general de la interfaz: suave y sin rebote. */
    fun <T> standard(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffnessFor(0.4f))

    /** Respuesta inmediata al pulsar. */
    fun <T> press(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffnessFor(0.15f))

    /** Solo tras un gesto con inercia (soltar un arrastre): un ligero rebote. */
    fun <T> momentum(): SpringSpec<T> =
        spring(dampingRatio = 0.8f, stiffness = stiffnessFor(0.35f))

    /**
     * Punto en el que se detendría un gesto si siguiera decelerando, igual que el desplazamiento
     * del sistema. Permite que un lanzamiento corto pero rápido cuente como intención clara.
     */
    fun project(velocityPxPerSecond: Float, decelerationRate: Float = 0.99f): Float =
        (velocityPxPerSecond / 1000f) * decelerationRate / (1f - decelerationRate)

    /** Resistencia progresiva al arrastrar más allá de un límite, en vez de un tope seco. */
    fun rubberBand(overshoot: Float, dimension: Float, constant: Float = 0.55f): Float {
        if (dimension <= 0f) return 0f
        val sign = if (overshoot < 0f) -1f else 1f
        val distance = abs(overshoot)
        return sign * (distance * dimension * constant) / (dimension + constant * distance)
    }
}

/**
 * `true` cuando el usuario ha desactivado las animaciones del sistema. Se usa para quitar los
 * movimientos decorativos (bucles, entradas escalonadas) manteniendo la información.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
}

/**
 * Clic con respuesta física: el elemento se hunde levemente en cuanto se toca (no al soltar)
 * y recupera su tamaño con un muelle si se cancela la pulsación.
 *
 * Debe ir al principio de la cadena para que la escala afecte también al fondo; con [shape] la
 * onda de pulsación respeta las esquinas redondeadas.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    shape: Shape? = null,
    pressedScale: Float = 0.97f,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = KadaiMotion.press(),
        label = "press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(if (shape != null) Modifier.clip(shape) else Modifier)
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = onClick
        )
}

/**
 * Entrada suave de una sección: aparece desde 16 dp más abajo con un pequeño retardo según su
 * orden. Solo se reproduce la primera vez que la pantalla aparece, no al volver a hacer scroll.
 */
fun Modifier.entrance(visible: Boolean, order: Int = 0): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reducedMotion) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow
            )
        },
        label = "entrance_$order"
    )
    // El retardo escalonado se simula desplazando el arranque de cada sección.
    val step = order.coerceIn(0, 6) * 0.18f
    val delayed = ((progress * (1f + step)) - step).coerceIn(0f, 1f)
    this.graphicsLayer {
        alpha = delayed
        translationY = if (reducedMotion) 0f else (1f - delayed) * 16f * density
    }
}
