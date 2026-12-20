package com.example.kadai.data.repository

import com.example.kadai.data.mock.MockData
import com.example.kadai.domain.model.User
import com.example.kadai.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeUserRepository : UserRepository {

    private val usersState = MutableStateFlow(MockData.users.toMutableList())

    internal fun userIds() = usersState.value.map { it.uid }

    internal fun finishDay(participants: Set<String>) {
        usersState.value = usersState.value.map { user ->
            user.copy(streak = if (user.uid in participants) user.streak + 1 else 0)
        }.toMutableList()
    }

    override fun observeUser(uid: String): Flow<User?> =
        usersState.map { list -> list.find { it.uid == uid } }

    override suspend fun getUser(uid: String): User? =
        usersState.value.find { it.uid == uid }

    override suspend fun saveUser(user: User) {
        val current = usersState.value.toMutableList()
        val index = current.indexOfFirst { it.uid == user.uid }
        if (index >= 0) current[index] = user else current.add(user)
        usersState.value = current
    }

    override suspend fun updateStreak(uid: String, streak: Int) {
        val user = getUser(uid) ?: return
        saveUser(user.copy(streak = streak))
    }

    override suspend fun isAppAdmin(uid: String): Boolean = uid in MockData.appAdminIds
}
