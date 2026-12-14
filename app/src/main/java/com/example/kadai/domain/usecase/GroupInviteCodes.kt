package com.example.kadai.domain.usecase

import java.text.Normalizer
import java.util.Locale

private const val CODE_LENGTH = 6

/**
 * Normaliza un código de invitación introducido por el usuario.
 * Elimina espacios, acentos y caracteres no alfanuméricos, y lo pasa a mayúsculas.
 */
fun normalizeInviteCode(raw: String): String =
    Normalizer.normalize(raw, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .uppercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() }

/**
 * Genera un código legible a partir del nombre del grupo. El código se guarda en el
 * grupo al crearlo y no cambia aunque se renombre.
 */
fun generateInviteCode(name: String): String {
    val base = normalizeInviteCode(name).take(CODE_LENGTH)
    return base.ifBlank { "KADAI" }
}

/**
 * Garantiza que el código generado no colisione con los códigos ya existentes.
 * Añade un sufijo numérico incremental cuando es necesario.
 */
fun uniqueInviteCode(name: String, existingCodes: Collection<String>): String {
    val base = generateInviteCode(name)
    val used = existingCodes.map(::normalizeInviteCode).toSet()
    if (base !in used) return base

    var suffix = 2
    while (true) {
        val candidate = (base.take(CODE_LENGTH) + suffix)
        if (candidate !in used) return candidate
        suffix++
    }
}

private const val MAX_ALLOCATION_ATTEMPTS = 50
private const val RANDOM_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

/**
 * Busca el primer código libre partiendo del nombre (`PANDIL`, `PANDIL2`, …). Si se
 * agotan los intentos, usa un código aleatorio sin caracteres ambiguos (0/O, 1/I).
 */
suspend fun allocateInviteCode(
    name: String,
    random: kotlin.random.Random = kotlin.random.Random.Default,
    isAvailable: suspend (String) -> Boolean
): String {
    val base = generateInviteCode(name)
    if (isAvailable(base)) return base
    for (suffix in 2..MAX_ALLOCATION_ATTEMPTS) {
        val candidate = base.take(CODE_LENGTH) + suffix
        if (isAvailable(candidate)) return candidate
    }
    while (true) {
        val candidate = (1..CODE_LENGTH)
            .map { RANDOM_ALPHABET[random.nextInt(RANDOM_ALPHABET.length)] }
            .joinToString("")
        if (isAvailable(candidate)) return candidate
    }
}
