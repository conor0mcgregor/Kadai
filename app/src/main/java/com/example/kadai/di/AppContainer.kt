package com.example.kadai.di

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
import com.example.kadai.domain.repository.ProofRepository
import com.example.kadai.domain.repository.RankingRepository
import com.example.kadai.domain.repository.UserRepository

/**
 * Contenedor manual de dependencias.
 *
 * Es el único punto que conoce las implementaciones concretas de los puertos del
 * dominio. Las pantallas y los ViewModels solo ven las interfaces.
 */
class AppContainer {

    val userRepository: UserRepository = FakeUserRepository()
    val authRepository: AuthRepository =
        FakeAuthRepository(userRepository, initialUserId = MockData.currentUserId)
    val groupRepository: GroupRepository = FakeGroupRepository()
    val challengeRepository: ChallengeRepository = FakeChallengeRepository()
    val proofRepository: ProofRepository = FakeProofRepository { groupId ->
        groupRepository.getMembershipsForGroup(groupId).map { it.userId }.toSet()
    }
    val rankingRepository: RankingRepository = FakeRankingRepository()
    val notificationRepository: NotificationRepository = FakeNotificationRepository()

    /** Usuario con la sesión iniciada; vacío si no hay sesión. */
    val currentUserId: String
        get() = authRepository.currentUserId.orEmpty()
}
