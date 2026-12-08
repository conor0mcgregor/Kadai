package com.example.kadai.app

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.example.kadai.ui.base.KadaiViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/** Estado del contenedor de la app: contador de notificaciones sin leer de la barra inferior. */
@OptIn(ExperimentalCoroutinesApi::class)
class KadaiShellViewModel(application: Application) : KadaiViewModel(application) {

    val unreadCount: StateFlow<Int> = container.authRepository.observeSession()
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(0)
            else container.notificationRepository.observeUnreadCount(uid).catch { emit(0) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
