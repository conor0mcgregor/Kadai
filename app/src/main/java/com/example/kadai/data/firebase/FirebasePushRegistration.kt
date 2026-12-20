package com.example.kadai.data.firebase

import com.example.kadai.domain.repository.AuthRepository
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Mantiene registrado el token FCM del dispositivo mientras hay sesión iniciada y lo
 * suscribe al tema [DAILY_CHALLENGE_TOPIC], por el que el backend avisa del nuevo reto.
 */
class FirebasePushRegistration(
    private val messaging: FirebaseMessaging,
    private val notifications: FirebaseNotificationRepository
) {

    fun start(scope: CoroutineScope, authRepository: AuthRepository) {
        scope.launch {
            authRepository.observeSession().collectLatest { uid ->
                if (uid != null) runCatching { register(uid) }
            }
        }
    }

    suspend fun register(uid: String, token: String? = null) {
        val current = token ?: messaging.token.await()
        notifications.registerPushToken(uid, current)
        messaging.subscribeToTopic(DAILY_CHALLENGE_TOPIC).await()
    }

    suspend fun unregister(uid: String) {
        runCatching { notifications.unregisterPushToken(uid, messaging.token.await()) }
        runCatching { messaging.unsubscribeFromTopic(DAILY_CHALLENGE_TOPIC).await() }
    }

    companion object {
        const val DAILY_CHALLENGE_TOPIC = "daily-challenge"
    }
}
