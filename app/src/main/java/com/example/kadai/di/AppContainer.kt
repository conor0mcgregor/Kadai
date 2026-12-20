package com.example.kadai.di

import android.content.Context
import com.example.kadai.BuildConfig
import com.example.kadai.data.firebase.FirebaseAuthRepository
import com.example.kadai.data.firebase.FirebaseChallengeRepository
import com.example.kadai.data.firebase.FirebaseGroupRepository
import com.example.kadai.data.firebase.FirebaseMediaStorage
import com.example.kadai.data.firebase.FirebaseNotificationRepository
import com.example.kadai.data.firebase.FirebaseProofRepository
import com.example.kadai.data.firebase.FirebasePushRegistration
import com.example.kadai.data.firebase.FirebaseRankingRepository
import com.example.kadai.data.firebase.FirebaseUserRepository
import com.example.kadai.data.local.SharedPreferencesRepository
import com.example.kadai.data.mock.MockData
import com.example.kadai.data.repository.FakeAuthRepository
import com.example.kadai.data.repository.FakeChallengeRepository
import com.example.kadai.data.repository.FakeGroupRepository
import com.example.kadai.data.repository.FakeNotificationRepository
import com.example.kadai.data.repository.FakeProofRepository
import com.example.kadai.data.repository.FakeRankingRepository
import com.example.kadai.data.repository.FakeUserRepository
import com.example.kadai.domain.repository.AuthRepository
import com.example.kadai.domain.repository.ChallengeRepository
import com.example.kadai.domain.repository.GroupRepository
import com.example.kadai.domain.repository.NotificationRepository
import com.example.kadai.domain.repository.PreferencesRepository
import com.example.kadai.domain.repository.ProofRepository
import com.example.kadai.domain.repository.RankingRepository
import com.example.kadai.domain.repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage

/**
 * Contenedor manual de dependencias.
 *
 * Es el único punto que conoce las implementaciones concretas de los puertos del
 * dominio. Las pantallas y los ViewModels solo ven las interfaces, de modo que cambiar
 * de los repositorios en memoria a Firebase no toca la UI ni el dominio.
 *
 * [useFirebase] sale de `BuildConfig.USE_FIREBASE`: `false` permite trabajar sin red
 * con los datos de ejemplo (cuentas de `MockData`, contraseña `kadai123`).
 */
class AppContainer(
    context: Context,
    useFirebase: Boolean = BuildConfig.USE_FIREBASE
) {

    val demoAccounts = if (useFirebase) emptyList() else MockData.users
    val demoPassword = if (useFirebase) "" else MockData.DEMO_PASSWORD

    val userRepository: UserRepository
    val authRepository: AuthRepository
    val groupRepository: GroupRepository
    val challengeRepository: ChallengeRepository
    val proofRepository: ProofRepository
    val rankingRepository: RankingRepository
    val notificationRepository: NotificationRepository

    /** Ajustes locales del dispositivo (tema claro u oscuro); iguales con y sin Firebase. */
    val preferencesRepository: PreferencesRepository = SharedPreferencesRepository(context)

    /** Registro del dispositivo para notificaciones push; `null` sin backend. */
    val pushRegistration: FirebasePushRegistration?

    init {
        if (useFirebase) {
            val auth = FirebaseAuth.getInstance()
            val firestore = FirebaseFirestore.getInstance()
            val functions = FirebaseFunctions.getInstance(FUNCTIONS_REGION)
            val storage = FirebaseStorage.getInstance()
            if (BuildConfig.USE_EMULATORS) {
                // 10.0.2.2 es el equipo anfitrión visto desde el emulador de Android.
                auth.useEmulator(EMULATOR_HOST, 9099)
                firestore.useEmulator(EMULATOR_HOST, 8085)
                functions.useEmulator(EMULATOR_HOST, 5001)
                storage.useEmulator(EMULATOR_HOST, 9199)
            }
            val media = FirebaseMediaStorage(storage, context.contentResolver)
            val notifications = FirebaseNotificationRepository(firestore)
            val push = FirebasePushRegistration(FirebaseMessaging.getInstance(), notifications)

            userRepository = FirebaseUserRepository(firestore, auth, media)
            authRepository = FirebaseAuthRepository(auth, firestore, functions) { uid -> push.unregister(uid) }
            groupRepository = FirebaseGroupRepository(firestore, media)
            challengeRepository = FirebaseChallengeRepository(firestore, auth, functions)
            proofRepository = FirebaseProofRepository(firestore, media)
            rankingRepository = FirebaseRankingRepository(firestore)
            notificationRepository = notifications
            pushRegistration = push
        } else {
            val groups = FakeGroupRepository()
            val users = FakeUserRepository()
            val proofs = FakeProofRepository()
            val rankings = FakeRankingRepository()
            val notices = FakeNotificationRepository()
            userRepository = users
            authRepository = FakeAuthRepository(users)
            groupRepository = groups
            proofRepository = proofs
            rankingRepository = rankings
            notificationRepository = notices
            challengeRepository = FakeChallengeRepository(groups, proofs, rankings, users, notices)
            pushRegistration = null
        }
    }

    /** Usuario con la sesión iniciada; vacío si no hay sesión. */
    val currentUserId: String
        get() = authRepository.currentUserId.orEmpty()

    private companion object {
        /** Región de las Cloud Functions (misma zona que Firestore, eur3). */
        const val FUNCTIONS_REGION = "europe-west1"
        const val EMULATOR_HOST = "10.0.2.2"
    }
}
