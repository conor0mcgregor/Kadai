package com.example.kadai.ui.screens.groups

data class InviteUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val groupId: String = "",
    val groupName: String = "",
    val photoUrl: String? = null,
    val inviteCode: String = "",
    /** Solo el administrador puede invalidar el código y generar otro. */
    val isAdmin: Boolean = false,
    val isRegenerating: Boolean = false,
    /** Resultado de la última regeneración (éxito o error). */
    val notice: String? = null
)
