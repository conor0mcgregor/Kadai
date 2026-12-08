package com.example.kadai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.ui.theme.Border
import com.example.kadai.ui.theme.PurplePrimary
import com.example.kadai.ui.theme.PurpleSoft
import com.example.kadai.ui.theme.SurfaceElevated
import com.example.kadai.ui.theme.TextMuted

/** Reacciones disponibles en una prueba. */
@Composable
fun ReactionBar(
    selected: Set<ReactionType>,
    counts: Map<ReactionType, Int>,
    enabled: Boolean,
    onToggle: (ReactionType) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ReactionType.entries.forEach { reaction ->
            val isSelected = reaction in selected
            val count = counts[reaction] ?: 0
            Row(
                modifier = Modifier
                    .pressable(enabled = enabled, shape = RoundedCornerShape(14.dp), pressedScale = 0.9f) {
                        onToggle(reaction)
                    }
                    .alpha(if (enabled) 1f else 0.5f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) PurplePrimary.copy(alpha = 0.18f) else SurfaceElevated)
                    .border(1.dp, if (isSelected) PurpleSoft else Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .semantics { contentDescription = "${reaction.label}: $count" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(text = reaction.emoji, fontSize = 13.sp)
                if (count > 0) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) PurpleSoft else TextMuted
                    )
                }
            }
        }
    }
}

val ReactionType.emoji: String
    get() = when (this) {
        ReactionType.FIRE -> "🔥"
        ReactionType.CLAP -> "👏"
        ReactionType.ROCKET -> "🚀"
        ReactionType.HEART -> "❤️"
        ReactionType.LAUGH -> "😂"
    }

val ReactionType.label: String
    get() = when (this) {
        ReactionType.FIRE -> "Fuego"
        ReactionType.CLAP -> "Aplauso"
        ReactionType.ROCKET -> "Cohete"
        ReactionType.HEART -> "Me encanta"
        ReactionType.LAUGH -> "Risa"
    }
