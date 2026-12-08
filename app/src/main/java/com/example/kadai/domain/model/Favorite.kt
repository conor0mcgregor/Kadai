package com.example.kadai.domain.model

/**
 * Prueba de otro usuario guardada como favorita.
 * Se guarda el grupo desde el que se vio para poder abrirla respetando la privacidad.
 */
data class Favorite(
    val userId: String,
    val proofId: String,
    val savedAt: Long,
    val groupId: String = ""
)
