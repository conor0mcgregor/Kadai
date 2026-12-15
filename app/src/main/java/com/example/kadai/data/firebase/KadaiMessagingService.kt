package com.example.kadai.data.firebase

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.kadai.MainActivity
import com.example.kadai.R
import com.example.kadai.app.KadaiApplication
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Recibe los mensajes FCM que envían las Cloud Functions (`functions/main.py`).
 *
 * Con la app en segundo plano Android muestra la notificación por sí mismo, en el canal
 * que indica el backend, y al tocarla abre [MainActivity] con los datos como extras. Con
 * la app abierta Android no la muestra: se construye aquí igual para no perder el aviso.
 */
class KadaiMessagingService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        val container = (application as KadaiApplication).container
        val uid = container.authRepository.currentUserId ?: return
        scope.launch { runCatching { container.pushRegistration?.register(uid, token) } }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        showNotification(
            context = this,
            title = title,
            body = body,
            data = message.data,
            channelId = message.notification?.channelId ?: channelFor(message.data[EXTRA_TYPE]),
            tag = message.notification?.tag
        )
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Claves de `data` (y de los extras del intent) que usa el backend. */
        const val EXTRA_TYPE = "type"
        const val EXTRA_RELATED_ID = "relatedId"
        const val EXTRA_GROUP_ID = "groupId"

        // Deben coincidir con `NOTIFICATION_CHANNELS` de `functions/kadai_rules.py`.
        const val CHANNEL_CHALLENGES = "kadai_challenges"
        const val CHANNEL_GROUPS = "kadai_groups"
        const val CHANNEL_SOCIAL = "kadai_social"

        /** Canal único de versiones anteriores; se borra para no duplicar ajustes. */
        private const val LEGACY_CHANNEL = "kadai_activity"

        fun channelFor(type: String?): String = when (type) {
            "NEW_CHALLENGE", "CHALLENGE_REMINDER", "CHALLENGE_CLOSED", "RANKING_UPDATED" -> CHANNEL_CHALLENGES
            "PROOF_VOTED", "REACTION_RECEIVED" -> CHANNEL_SOCIAL
            else -> CHANNEL_GROUPS
        }

        /**
         * Crea los canales (Android 8+). Se llama al arrancar la app. Cada categoría se
         * puede silenciar por separado desde los ajustes de notificaciones del sistema.
         */
        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannels(
                listOf(
                    NotificationChannel(
                        CHANNEL_CHALLENGES,
                        "Retos diarios",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply { description = "Nuevo reto, recordatorio antes del cierre y resultados" },
                    NotificationChannel(
                        CHANNEL_GROUPS,
                        "Actividad de tus grupos",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply { description = "Pruebas de tus amigos y nuevos miembros" },
                    NotificationChannel(
                        CHANNEL_SOCIAL,
                        "Reacciones y votos",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply { description = "Votos y reacciones a tus pruebas" }
                )
            )
            manager.deleteNotificationChannel(LEGACY_CHANNEL)
        }

        private fun showNotification(
            context: Context,
            title: String,
            body: String,
            data: Map<String, String>,
            channelId: String,
            tag: String?
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) return
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { listOf(EXTRA_TYPE, EXTRA_RELATED_ID, EXTRA_GROUP_ID).forEach { putExtra(it, data[it]) } }
            val id = (tag ?: "$title$body${System.currentTimeMillis()}").hashCode()
            // Un requestCode por notificación: si no, todas compartirían los extras de la última.
            val pendingIntent = PendingIntent.getActivity(
                context, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.kadai_purple))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(tag, id, notification)
        }
    }
}
