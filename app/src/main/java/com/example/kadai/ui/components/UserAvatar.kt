package com.example.kadai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.kadai.ui.theme.PurplePrimary

/** Avatar circular con foto remota/local y una inicial legible como alternativa. */
@Composable
fun UserAvatar(
    name: String,
    photoUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    contentDescription: String? = "Foto de perfil de $name"
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(PurplePrimary, Color(0xFF9333EA))), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        val reference = photoUrl?.takeIf(String::isNotBlank)
        if (reference == null) {
            AvatarInitial(name)
        } else {
            SubcomposeAsyncImage(
                model = reference,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { AvatarInitial(name) },
                error = { AvatarInitial(name) }
            )
        }
    }
}

@Composable
private fun AvatarInitial(name: String) {
    Text(
        text = name.trim().firstOrNull()?.uppercase() ?: "?",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = Color.White
    )
}
