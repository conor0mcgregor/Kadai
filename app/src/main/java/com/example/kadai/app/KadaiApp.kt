package com.example.kadai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.kadai.ui.components.KadaiBottomNav
import com.example.kadai.ui.navigation.KadaiNavHost
import com.example.kadai.ui.navigation.PRE_LOGIN_ROUTES
import com.example.kadai.ui.navigation.Routes
import com.example.kadai.ui.navigation.route
import com.example.kadai.ui.screens.notifications.NotificationTarget
import com.example.kadai.ui.theme.Background

/**
 * Contenedor principal de la aplicación.
 * Centraliza la estructura general con Scaffold, NavHost y la barra inferior compartida.
 *
 * [pendingTarget] es el destino de una notificación push que se acaba de tocar: se abre
 * en cuanto hay sesión (si la app arrancaba, después del splash o del login).
 */
@Composable
fun KadaiApp(
    navController: NavHostController = rememberNavController(),
    shellViewModel: KadaiShellViewModel = viewModel(),
    pendingTarget: NotificationTarget? = null,
    onTargetHandled: () -> Unit = {}
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val unreadCount by shellViewModel.unreadCount.collectAsStateWithLifecycle()

    LaunchedEffect(pendingTarget, currentRoute) {
        if (pendingTarget != null && currentRoute != null && currentRoute !in PRE_LOGIN_ROUTES) {
            navController.navigate(pendingTarget.route()) { launchSingleTop = true }
            onTargetHandled()
        }
    }

    // Los detalles de grupo conservan la pestaña para que Inicio siga siempre a mano.
    val tabByRoute = mapOf(
        Routes.HOME to "home",
        Routes.GROUPS to "groups",
        Routes.GROUP_DETAIL to "groups",
        Routes.CREATE_GROUP to "groups",
        Routes.JOIN_GROUP to "groups",
        Routes.MANAGE_MEMBERS to "groups",
        Routes.INVITE to "groups",
        Routes.RANKING to "groups",
        Routes.CHALLENGE_HISTORY to "groups",
        Routes.GROUP_PROOFS to "groups",
        Routes.CHALLENGE_TODAY to "challenge",
        Routes.NOTIFICATIONS to "notifs",
        Routes.PROFILE to "profile"
    )
    val shouldShowBottomBar = currentRoute in tabByRoute

    // Se recuerda a nivel de la app: al volver a Inicio no se vuelve a pedir el permiso.
    var notificationPermissionAsked by rememberSaveable { mutableStateOf(false) }
    if (currentRoute == Routes.HOME) {
        RequestNotificationPermission(
            alreadyAsked = notificationPermissionAsked,
            onAsked = { notificationPermissionAsked = true }
        )
    }

    Scaffold(
        containerColor = Background,
        bottomBar = {
            if (shouldShowBottomBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Background.copy(alpha = 0.95f), Background),
                                startY = 0f,
                                endY = 160f
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    KadaiBottomNav(
                        currentRoute = tabByRoute[currentRoute] ?: "home",
                        notifCount = unreadCount,
                        availableRoutes = setOf("home", "groups", "challenge", "notifs", "profile"),
                        onRouteChange = { tab ->
                            val target = when (tab) {
                                "home" -> Routes.HOME
                                "groups" -> Routes.GROUPS
                                "notifs" -> Routes.NOTIFICATIONS
                                "profile" -> Routes.PROFILE
                                "challenge" -> Routes.CHALLENGE_TODAY
                                else -> null
                            }
                            when (target) {
                                null -> Unit
                                Routes.CHALLENGE_TODAY -> navController.navigate(target)
                                else -> navController.navigate(target) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        // Se consumen los insets que ya aplica el Scaffold para que las pantallas que piden
        // statusBarsPadding()/navigationBarsPadding() no los sumen dos veces.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
        ) {
            KadaiNavHost(navController = navController)
        }
    }
}

/**
 * Pide el permiso de notificaciones (Android 13+) la primera vez que se llega al inicio
 * con sesión iniciada, para avisar del reto diario. Si se deniega la app sigue funcionando.
 */
@Composable
private fun RequestNotificationPermission(alreadyAsked: Boolean, onAsked: () -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(alreadyAsked) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted && !alreadyAsked) {
            onAsked()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
