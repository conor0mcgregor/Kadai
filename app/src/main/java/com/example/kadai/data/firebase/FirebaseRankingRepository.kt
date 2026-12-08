package com.example.kadai.data.firebase

import com.example.kadai.domain.model.Score
import com.example.kadai.domain.repository.RankingRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Puntuaciones en `groups/{groupId}/scores/{dailyChallengeId}_{uid}`. Solo las escribe
 * la Cloud Function de cierre, por lo que el cliente únicamente lee y agrega.
 */
class FirebaseRankingRepository(private val firestore: FirebaseFirestore) : RankingRepository {

    private fun scores(groupId: String) =
        firestore.collection(Fs.GROUPS).document(groupId).collection(Fs.SCORES)

    override fun observeRankingForGroup(groupId: String): Flow<List<Score>> =
        scores(groupId).snapshotFlow().map { snapshot ->
            snapshot.documents.mapNotNull { it.toScore(groupId) }
                .groupBy { it.userId }
                .map { (userId, list) ->
                    Score(
                        groupId = groupId,
                        userId = userId,
                        dailyChallengeId = "",
                        completionPoints = list.sumOf { it.completionPoints },
                        positionPoints = list.sumOf { it.positionPoints },
                        timePoints = list.sumOf { it.timePoints },
                        totalPoints = list.sumOf { it.totalPoints },
                        calculatedAt = list.maxOf { it.calculatedAt }
                    )
                }
                .sortedByDescending { it.totalPoints }
        }

    override suspend fun getTotalPointsForUser(userId: String, groupId: String): Int =
        scores(groupId).whereEqualTo("userId", userId).get().await()
            .documents.mapNotNull { it.toScore(groupId) }.sumOf { it.totalPoints }

    override suspend fun getScoresForChallenge(dailyChallengeId: String, groupId: String): List<Score> =
        scores(groupId).whereEqualTo("dailyChallengeId", dailyChallengeId).get().await()
            .documents.mapNotNull { it.toScore(groupId) }

    private fun DocumentSnapshot.toScore(groupId: String): Score? {
        if (!exists()) return null
        return Score(
            groupId = groupId,
            userId = getString("userId").orEmpty(),
            dailyChallengeId = getString("dailyChallengeId").orEmpty(),
            completionPoints = getLong("completionPoints")?.toInt() ?: 0,
            positionPoints = getLong("positionPoints")?.toInt() ?: 0,
            timePoints = getLong("timePoints")?.toInt() ?: 0,
            totalPoints = getLong("totalPoints")?.toInt() ?: 0,
            calculatedAt = millis("calculatedAt") ?: 0L
        )
    }
}
