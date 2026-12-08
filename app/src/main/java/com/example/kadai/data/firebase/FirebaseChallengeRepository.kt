package com.example.kadai.data.firebase

import com.example.kadai.domain.model.Challenge
import com.example.kadai.domain.model.ChallengeStatus
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.repository.ChallengeRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Catálogo (`challenges/{id}`) y publicaciones diarias (`dailyChallenges/{AAAA-MM-DD}`).
 * Las publicaciones solo las crea y cierra el backend (Cloud Functions).
 */
class FirebaseChallengeRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val functions: FirebaseFunctions
) : ChallengeRepository {

    private val challenges get() = firestore.collection(Fs.CHALLENGES)
    private val dailies get() = firestore.collection(Fs.DAILY_CHALLENGES)

    override fun observeActiveChallenge(): Flow<DailyChallenge?> =
        dailies.whereEqualTo("status", DailyChallengeStatus.OPEN.name).snapshotFlow().map { snapshot ->
            snapshot.documents.mapNotNull { it.toDaily() }.maxByOrNull { it.publishedAt }
        }

    override suspend fun getActiveChallenge(): DailyChallenge? =
        dailies.whereEqualTo("status", DailyChallengeStatus.OPEN.name).get().await()
            .documents.mapNotNull { it.toDaily() }.maxByOrNull { it.publishedAt }

    override suspend fun getDailyChallenge(dailyChallengeId: String): DailyChallenge? =
        if (dailyChallengeId.isBlank()) null else dailies.document(dailyChallengeId).get().await().toDaily()

    override suspend fun getChallenge(challengeId: String): Challenge? =
        if (challengeId.isBlank()) null else challenges.document(challengeId).get().await().toChallenge()

    override suspend fun getChallengeHistory(): List<DailyChallenge> =
        dailies.whereEqualTo("status", DailyChallengeStatus.CLOSED.name).get().await()
            .documents.mapNotNull { it.toDaily() }
            .sortedByDescending { it.publishedAt }

    override suspend fun proposeChallenge(challenge: Challenge) {
        val doc = if (challenge.challengeId.isBlank()) challenges.document()
        else challenges.document(challenge.challengeId)
        doc.set(
            mapOf(
                "title" to challenge.title,
                "description" to challenge.description,
                "category" to challenge.category,
                "createdBy" to (auth.currentUser?.uid ?: challenge.createdBy),
                "status" to ChallengeStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    override fun observeCatalog(): Flow<List<Challenge>> =
        challenges.snapshotFlow().map { snapshot ->
            snapshot.documents.mapNotNull { it.toChallenge() }.sortedByDescending { it.createdAt }
        }

    override suspend fun updateChallengeStatus(challengeId: String, status: ChallengeStatus) {
        challenges.document(challengeId).update(
            mapOf(
                "status" to status.name,
                "reviewedBy" to auth.currentUser?.uid,
                "reviewedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /** La publicación la hace la Cloud Function `publish_now`, que comprueba el rol. */
    override suspend fun publishChallengeNow() {
        functions.getHttpsCallable("publish_now").call().await()
    }

    private fun DocumentSnapshot.toDaily(): DailyChallenge? {
        if (!exists()) return null
        return DailyChallenge(
            dailyChallengeId = id,
            challengeId = getString("challengeId").orEmpty(),
            publishedAt = millis("publishedAt") ?: 0L,
            closesAt = millis("closesAt") ?: 0L,
            status = getString("status").toEnum(DailyChallengeStatus.OPEN)
        )
    }

    private fun DocumentSnapshot.toChallenge(): Challenge? {
        if (!exists()) return null
        return Challenge(
            challengeId = id,
            title = getString("title").orEmpty(),
            description = getString("description").orEmpty(),
            category = getString("category").orEmpty(),
            createdBy = getString("createdBy").orEmpty(),
            status = getString("status").toEnum(ChallengeStatus.PENDING),
            createdAt = millis("createdAt") ?: 0L
        )
    }
}
