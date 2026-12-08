package com.example.kadai.ui.screens.splash

import android.app.Application
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.kadai.ui.base.KadaiViewModel
import com.example.kadai.ui.components.KadaiLogoMark
import com.example.kadai.ui.components.RadialAccentBackground
import com.example.kadai.ui.theme.Background
import com.example.kadai.ui.theme.KadaiTheme
import com.example.kadai.ui.theme.PurpleSoft
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Destino tras el arranque. */
enum class SplashDestination { HOME, LOGIN }

private const val MIN_SPLASH_MS = 900L

class SplashViewModel(application: Application) : KadaiViewModel(application) {

    private val _destination = MutableStateFlow<SplashDestination?>(null)
    val destination = _destination.asStateFlow()

    init {
        viewModelScope.launch {
            delay(MIN_SPLASH_MS)
            _destination.value = if (container.authRepository.currentUserId.isNullOrBlank()) {
                SplashDestination.LOGIN
            } else {
                SplashDestination.HOME
            }
        }
    }
}

@Composable
fun SplashRoute(
    onNavigate: (SplashDestination) -> Unit,
    viewModel: SplashViewModel = viewModel()
) {
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    LaunchedEffect(destination) {
        destination?.let(onNavigate)
    }
    SplashScreen()
}

/** Pantalla de arranque (P-01): logotipo animado mientras se comprueba la sesión. */
@Composable
fun SplashScreen() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 700))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        RadialAccentBackground()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            KadaiLogoMark(
                modifier = Modifier
                    .alpha(progress.value)
                    .scale(0.85f + 0.15f * progress.value)
            )
            Spacer(modifier = Modifier.height(40.dp))
            CircularProgressIndicator(
                color = PurpleSoft,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0F12)
@Composable
private fun SplashPreview() {
    KadaiTheme { SplashScreen() }
}
