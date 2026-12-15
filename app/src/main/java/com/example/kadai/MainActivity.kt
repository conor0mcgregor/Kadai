package com.example.kadai

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kadai.app.KadaiApp
import com.example.kadai.app.KadaiApplication
import com.example.kadai.data.firebase.KadaiMessagingService
import com.example.kadai.domain.model.NotificationType
import com.example.kadai.domain.model.ThemeMode
import com.example.kadai.ui.screens.notifications.NotificationTarget
import com.example.kadai.ui.screens.notifications.notificationTarget
import com.example.kadai.ui.theme.KadaiTheme
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Punto de entrada de la aplicación.
 * Configura edge-to-edge, aplica el tema elegido en Ajustes y delega la interfaz en KadaiApp.
 * Si se abre al tocar una notificación push, pasa su destino a KadaiApp para abrirlo.
 */
class MainActivity : ComponentActivity() {

    private val pendingTarget = MutableStateFlow<NotificationTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Al recrear la actividad (rotación) el intent original ya se atendió.
        if (savedInstanceState == null) handleNotificationIntent(intent)
        val preferences = (application as KadaiApplication).container.preferencesRepository
        setContent {
            val themeMode by preferences.themeMode.collectAsStateWithLifecycle()
            val target by pendingTarget.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            KadaiTheme(darkTheme = darkTheme) {
                KadaiApp(
                    pendingTarget = target,
                    onTargetHandled = { pendingTarget.value = null }
                )
            }
        }
    }

    /** Con `singleTop`, tocar una notificación con la app abierta llega aquí. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    /** Los datos del push (`type`, `relatedId`, `groupId`) llegan como extras del intent. */
    private fun handleNotificationIntent(intent: Intent?) {
        val type = intent?.getStringExtra(KadaiMessagingService.EXTRA_TYPE)
            ?.let { raw -> NotificationType.entries.firstOrNull { it.name == raw } }
            ?: return
        pendingTarget.value = notificationTarget(
            type = type,
            relatedId = intent.getStringExtra(KadaiMessagingService.EXTRA_RELATED_ID),
            groupId = intent.getStringExtra(KadaiMessagingService.EXTRA_GROUP_ID)
        )
        intent.removeExtra(KadaiMessagingService.EXTRA_TYPE)
    }
}
