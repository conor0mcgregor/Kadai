package com.example.kadai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.kadai.data.mock.MockData
import com.example.kadai.ui.screens.profile.ChallengeCatalogScreen
import com.example.kadai.ui.screens.profile.EditProfileScreen
import com.example.kadai.ui.screens.profile.FavoritesScreen
import com.example.kadai.ui.screens.profile.MyGalleryScreen
import com.example.kadai.ui.screens.profile.NotificationsScreen
import com.example.kadai.ui.screens.profile.ProfileScreen
import com.example.kadai.ui.screens.profile.SettingsScreen
import com.example.kadai.ui.screens.profile.UserGalleryScreen
import com.example.kadai.ui.screens.home.HomeScreen
import com.example.kadai.ui.screens.login.LoginScreen

/**
 * Grafo de navegación centralizado de Kadai.
 *
 * Para agregar nuevas pantallas: añadir el composable() correspondiente aquí
 * y registrar la ruta en Routes.kt. No es necesario modificar MainActivity.
 */
@Composable
fun KadaiNavHost(
    navController: NavHostController,
    startDestination: String = Routes.LOGIN
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginClick = { _, _ ->
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onGoogleClick = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onRegisterClick = { /* TODO: registrar ruta cuando exista la pantalla */ },
                onForgotClick   = { /* TODO: registrar ruta cuando exista la pantalla */ }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                userName        = "Alex García",
                userInitial     = "A",
                userPoints      = 1840,
                userRankPosition = 2,
                challengesCount = 12,
                streakDays      = 7,
                notifCount      = 3,
                onProfileClick  = { navController.navigate(Routes.PROFILE) }
            )
        }

        composable(Routes.PROFILE) {
            ProfileScreen(
                onEdit = { navController.navigate(Routes.EDIT_PROFILE) },
                onGallery = { navController.navigate(Routes.MY_GALLERY) },
                onUserGallery = { navController.navigate("user_gallery/user_sara") },
                onFavorites = { navController.navigate(Routes.FAVORITES) },
                onNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
                onChallengeCatalog = { navController.navigate(Routes.CHALLENGE_CATALOG) }
            )
        }
        composable(Routes.EDIT_PROFILE) {
            val user = MockData.users.first { it.uid == MockData.currentUserId }
            EditProfileScreen(user.username, onSave = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
        }
        composable(Routes.MY_GALLERY) { MyGalleryScreen() }
        composable(Routes.USER_GALLERY, arguments = listOf(navArgument("userId") { defaultValue = "user_sara" })) { entry ->
            val userId = entry.arguments?.getString("userId") ?: "user_sara"
            val user = MockData.users.first { it.uid == userId }
            UserGalleryScreen(user.username, MockData.proofs.filter { it.userId == userId })
        }
        composable(Routes.FAVORITES) { FavoritesScreen() }
        composable(Routes.NOTIFICATIONS) { NotificationsScreen() }
        composable(Routes.CHALLENGE_CATALOG) { ChallengeCatalogScreen() }
        composable(Routes.SETTINGS) {
            SettingsScreen(onLogout = {
                navController.navigate(Routes.LOGIN) { popUpTo(Routes.HOME) { inclusive = true } }
            })
        }
    }
}
