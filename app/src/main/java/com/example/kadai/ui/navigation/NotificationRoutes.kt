package com.example.kadai.ui.navigation

import com.example.kadai.ui.screens.notifications.NotificationTarget

/** Ruta de la pantalla que abre una notificación (centro de avisos o push). */
fun NotificationTarget.route(): String = when (this) {
    is NotificationTarget.Challenge -> Routes.challengeDetail(dailyChallengeId)
    is NotificationTarget.Proof -> Routes.proofDetail(proofId, groupId)
    is NotificationTarget.Ranking -> Routes.ranking(groupId)
    is NotificationTarget.Group -> Routes.groupDetail(groupId)
}

/** Pantallas previas a iniciar sesión: una notificación no puede abrirse desde ellas. */
val PRE_LOGIN_ROUTES = setOf(Routes.SPLASH, Routes.LOGIN, Routes.REGISTER, Routes.FORGOT_PASSWORD)
