package com.example.kadai.ui.screens.profile

data class ProfileGroupItem(
    val groupId: String,
    val name: String,
    val photoUrl: String?,
    val points: Int
)

data class ProfileUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val username: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val streak: Int = 0,
    val completedChallenges: Int = 0,
    /** Porcentaje de retos completados desde el alta, o `null` si aún no hubo ninguno. */
    val completionRate: Int? = null,
    val totalPoints: Int = 0,
    val groups: List<ProfileGroupItem> = emptyList(),
    val isAppAdmin: Boolean = false
)
