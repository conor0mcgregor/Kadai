package com.example.kadai.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import com.example.kadai.ui.components.KadaiMotion
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.kadai.ui.screens.admin.AdminChallengesRoute
import com.example.kadai.ui.screens.challenge.ChallengeDetailRoute
import com.example.kadai.ui.screens.challenge.ChallengeHistoryRoute
import com.example.kadai.ui.screens.challenge.ProposeChallengeRoute
import com.example.kadai.ui.screens.challenge.SubmitProofRoute
import com.example.kadai.ui.screens.challenge.TodayChallengeRoute
import com.example.kadai.ui.screens.groups.CreateGroupRoute
import com.example.kadai.ui.screens.groups.GroupDetailRoute
import com.example.kadai.ui.screens.groups.GroupsRoute
import com.example.kadai.ui.screens.groups.InviteRoute
import com.example.kadai.ui.screens.groups.JoinGroupRoute
import com.example.kadai.ui.screens.groups.ManageMembersRoute
import com.example.kadai.ui.screens.groups.RankingRoute
import com.example.kadai.ui.screens.home.HomeRoute
import com.example.kadai.ui.screens.login.ForgotPasswordRoute
import com.example.kadai.ui.screens.login.LoginRoute
import com.example.kadai.ui.screens.login.RegisterRoute
import com.example.kadai.ui.screens.notifications.NotificationTarget
import com.example.kadai.ui.screens.notifications.NotificationsRoute
import com.example.kadai.ui.screens.profile.EditProfileRoute
import com.example.kadai.ui.screens.profile.FavoritesRoute
import com.example.kadai.ui.screens.profile.MyGalleryRoute
import com.example.kadai.ui.screens.profile.ProfileActions
import com.example.kadai.ui.screens.profile.ProfileRoute
import com.example.kadai.ui.screens.profile.SettingsRoute
import com.example.kadai.ui.screens.profile.UserGalleryRoute
import com.example.kadai.ui.screens.proof.GroupProofsRoute
import com.example.kadai.ui.screens.proof.ProofDetailRoute
import com.example.kadai.ui.screens.splash.SplashDestination
import com.example.kadai.ui.screens.splash.SplashRoute

private val TabRoutes = setOf(Routes.HOME, Routes.GROUPS, Routes.NOTIFICATIONS, Routes.PROFILE)

/** Entre pestañas de la barra inferior no hay jerarquía, así que se funden sin desplazarse. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    initialState.destination.route in TabRoutes && targetState.destination.route in TabRoutes

private fun tabFadeIn(): EnterTransition = fadeIn(tween(220, delayMillis = 60))

private fun tabFadeOut(): ExitTransition = fadeOut(tween(120))

/**
 * Grafo de navegación centralizado de Kadai.
 *
 * Para agregar nuevas pantallas: añadir el composable() correspondiente aquí
 * y registrar la ruta en Routes.kt. No es necesario modificar MainActivity.
 */
@Composable
fun KadaiNavHost(
    navController: NavHostController,
    startDestination: String = Routes.SPLASH
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            if (isTabSwitch()) tabFadeIn() else slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = KadaiMotion.standard(),
                initialOffset = { it / 8 }
            ) + fadeIn(tween(220))
        },
        exitTransition = {
            if (isTabSwitch()) tabFadeOut() else slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = KadaiMotion.standard(),
                targetOffset = { it / 16 }
            ) + fadeOut(tween(160))
        },
        // Al volver se recorre el mismo camino a la inversa: lo que entró por la derecha sale por ella.
        popEnterTransition = {
            if (isTabSwitch()) tabFadeIn() else slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = KadaiMotion.standard(),
                initialOffset = { it / 16 }
            ) + fadeIn(tween(220))
        },
        popExitTransition = {
            if (isTabSwitch()) tabFadeOut() else slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = KadaiMotion.standard(),
                targetOffset = { it / 8 }
            ) + fadeOut(tween(160))
        }
    ) {
        composable(Routes.SPLASH) {
            SplashRoute(
                onNavigate = { destination ->
                    val target = when (destination) {
                        SplashDestination.HOME -> Routes.HOME
                        SplashDestination.LOGIN -> Routes.LOGIN
                    }
                    navController.navigate(target) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LOGIN) {
            LoginRoute(
                onLoggedIn = { navController.navigateToHomeClearingAuth() },
                onRegisterClick = { navController.navigate(Routes.REGISTER) },
                onForgotClick = { navController.navigate(Routes.FORGOT_PASSWORD) }
            )
        }

        composable(Routes.REGISTER) {
            RegisterRoute(
                onBack = { navController.popBackStack() },
                onRegistered = { navController.navigateToHomeClearingAuth() }
            )
        }

        composable(Routes.FORGOT_PASSWORD) {
            ForgotPasswordRoute(onBack = { navController.popBackStack() })
        }

        composable(Routes.HOME) {
            HomeRoute(
                onGroupClick = { groupId ->
                    navController.navigate(Routes.groupDetail(groupId))
                },
                onChallengeClick = { dailyChallengeId ->
                    navController.navigate(Routes.challengeDetail(dailyChallengeId))
                },
                onGroupsClick = { navController.navigate(Routes.GROUPS) },
                onCreateGroupClick = { navController.navigate(Routes.CREATE_GROUP) }
            )
        }

        composable(Routes.GROUPS) {
            GroupsRoute(
                onGroupClick = { groupId ->
                    navController.navigate(Routes.groupDetail(groupId))
                },
                onCreateGroupClick = { navController.navigate(Routes.CREATE_GROUP) },
                onJoinGroupClick = { navController.navigate(Routes.JOIN_GROUP) }
            )
        }

        composable(Routes.CREATE_GROUP) {
            CreateGroupRoute(
                onBack = { navController.popBackStack() },
                onCreated = { groupId ->
                    // El formulario sale de la pila: al volver no debe reabrirse el grupo.
                    navController.navigate(Routes.groupDetail(groupId)) {
                        popUpTo(Routes.CREATE_GROUP) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.JOIN_GROUP) {
            JoinGroupRoute(
                onBack = { navController.popBackStack() },
                onJoined = { groupId ->
                    navController.navigate(Routes.groupDetail(groupId)) {
                        popUpTo(Routes.JOIN_GROUP) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.GROUP_DETAIL) { entry ->
            val groupId = entry.arguments?.getString("groupId").orEmpty()
            GroupDetailRoute(
                groupId = groupId,
                onBack = { navController.popBackStack() },
                onManageMembers = { id -> navController.navigate(Routes.manageMembers(id)) },
                onInvite = { id -> navController.navigate(Routes.invite(id)) },
                onRanking = { id -> navController.navigate(Routes.ranking(id)) },
                onHistory = { id -> navController.navigate(Routes.challengeHistory(id)) },
                onGroupProofs = { id -> navController.navigate(Routes.groupProofs(id)) },
                onGroupGone = {
                    navController.navigate(Routes.GROUPS) {
                        popUpTo(Routes.HOME)
                    }
                },
                onMemberClick = { userId -> navController.navigate(Routes.userGallery(userId)) }
            )
        }

        composable(Routes.MANAGE_MEMBERS) { entry ->
            val groupId = entry.arguments?.getString("groupId").orEmpty()
            ManageMembersRoute(
                groupId = groupId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.INVITE) { entry ->
            val groupId = entry.arguments?.getString("groupId").orEmpty()
            InviteRoute(
                groupId = groupId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.RANKING) { entry ->
            val groupId = entry.arguments?.getString("groupId").orEmpty()
            RankingRoute(
                groupId = groupId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.CHALLENGE_TODAY) {
            TodayChallengeRoute(
                onOpenChallenge = { dailyChallengeId ->
                    navController.navigate(Routes.challengeDetail(dailyChallengeId)) {
                        popUpTo(Routes.CHALLENGE_TODAY) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.CHALLENGE_DETAIL) { entry ->
            val dailyChallengeId = entry.arguments?.getString("dailyChallengeId").orEmpty()
            ChallengeDetailRoute(
                dailyChallengeId = dailyChallengeId,
                onBack = { navController.popBackStack() },
                onSubmitProof = { navController.navigate(Routes.SUBMIT_PROOF) },
                onViewGroupProofs = { groupId ->
                    navController.navigate(Routes.groupProofs(groupId))
                },
                onProposeChallenge = { navController.navigate(Routes.PROPOSE_CHALLENGE) },
                onViewHistory = { groupId ->
                    navController.navigate(Routes.challengeHistory(groupId))
                },
                onViewMyProof = { proofId ->
                    navController.navigate(Routes.proofDetail(proofId, ""))
                }
            )
        }

        composable(Routes.SUBMIT_PROOF) {
            SubmitProofRoute(
                onBack = { navController.popBackStack() },
                onSubmitted = { navController.popBackStack() }
            )
        }

        composable(Routes.GROUP_PROOFS) { entry ->
            val groupId = entry.arguments?.getString("groupId").orEmpty()
            GroupProofsRoute(
                groupId = groupId,
                onBack = { navController.popBackStack() },
                onOpenProof = { proofGroupId, proofId ->
                    navController.navigate(Routes.proofDetail(proofId, proofGroupId))
                }
            )
        }

        composable(
            route = Routes.PROOF_DETAIL,
            arguments = listOf(
                navArgument("proofId") { type = NavType.StringType },
                navArgument("groupId") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { entry ->
            val proofId = entry.arguments?.getString("proofId").orEmpty()
            val groupId = entry.arguments?.getString("groupId").orEmpty()
            ProofDetailRoute(
                proofId = proofId,
                groupId = groupId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.CHALLENGE_HISTORY) { entry ->
            val groupId = entry.arguments?.getString("groupId").orEmpty()
            ChallengeHistoryRoute(
                groupId = groupId,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.PROPOSE_CHALLENGE) {
            ProposeChallengeRoute(onBack = { navController.popBackStack() })
        }

        composable(Routes.PROFILE) {
            ProfileRoute(
                actions = ProfileActions(
                    onEdit = { navController.navigate(Routes.EDIT_PROFILE) },
                    onGallery = { navController.navigate(Routes.MY_GALLERY) },
                    onFavorites = { navController.navigate(Routes.FAVORITES) },
                    onNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    onProposeChallenge = { navController.navigate(Routes.PROPOSE_CHALLENGE) },
                    onAdminChallenges = { navController.navigate(Routes.ADMIN_CHALLENGES) },
                    onGroupClick = { groupId -> navController.navigate(Routes.groupDetail(groupId)) }
                )
            )
        }

        composable(Routes.EDIT_PROFILE) {
            EditProfileRoute(onBack = { navController.popBackStack() })
        }

        composable(Routes.MY_GALLERY) {
            MyGalleryRoute(
                onBack = { navController.popBackStack() },
                onProofClick = { proofId, groupId -> navController.navigate(Routes.proofDetail(proofId, groupId)) }
            )
        }

        composable(Routes.USER_GALLERY) { entry ->
            val userId = entry.arguments?.getString("userId").orEmpty()
            UserGalleryRoute(
                userId = userId,
                onBack = { navController.popBackStack() },
                onProofClick = { proofId, groupId -> navController.navigate(Routes.proofDetail(proofId, groupId)) }
            )
        }

        composable(Routes.FAVORITES) {
            FavoritesRoute(
                onBack = { navController.popBackStack() },
                onProofClick = { proofId, groupId -> navController.navigate(Routes.proofDetail(proofId, groupId)) }
            )
        }

        composable(Routes.NOTIFICATIONS) {
            NotificationsRoute(
                onOpen = { target ->
                    val route = when (target) {
                        is NotificationTarget.Challenge -> Routes.challengeDetail(target.dailyChallengeId)
                        is NotificationTarget.Proof -> Routes.proofDetail(target.proofId, target.groupId)
                        is NotificationTarget.Ranking -> Routes.ranking(target.groupId)
                        is NotificationTarget.Group -> Routes.groupDetail(target.groupId)
                    }
                    navController.navigate(route)
                }
            )
        }

        composable(Routes.ADMIN_CHALLENGES) {
            AdminChallengesRoute(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            SettingsRoute(
                onBack = { navController.popBackStack() },
                onSignedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}

/** Entra en la app eliminando del historial las pantallas de acceso. */
private fun NavHostController.navigateToHomeClearingAuth() {
    navigate(Routes.HOME) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
