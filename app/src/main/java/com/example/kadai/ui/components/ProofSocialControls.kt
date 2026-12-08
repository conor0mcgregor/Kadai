package com.example.kadai.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

@Composable
fun VoteButtons(
    positiveSelected: Boolean = false,
    negativeSelected: Boolean = false,
    onPositive: () -> Unit = {},
    onNegative: () -> Unit = {}
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(positiveSelected, onPositive, label = { Text("👍") })
        FilterChip(negativeSelected, onNegative, label = { Text("👎") })
    }
}

@Composable
fun ReactionBar(onReaction: (String) -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("🔥", "👏", "🚀").forEach { emoji ->
            FilterChip(false, { onReaction(emoji) }, label = { Text(emoji) })
        }
    }
}
