package com.example.kadai.domain.usecase

import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

/** Longitud de los códigos de invitación nuevos. */
const val INVITE_CODE_LENGTH = 10

private const val UPPERCASE = "ABCDEFGHJKLMNPQRSTUVWXYZ"
private const val LOWERCASE = "abcdefghijkmnpqrstuvwxyz"
private const val DIGITS = "23456789"

/**
 * Alfabeto de los códigos: mayúsculas, minúsculas y números sin los caracteres que se
 * confunden al leerlos o dictarlos (0/O/o, 1/I/l). 56 símbolos y 10 posiciones dan unas
 * 3·10^17 combinaciones (~58 bits), por lo que el código no se puede adivinar ni deducir
 * del nombre del grupo como ocurría antes.
 */
const val INVITE_CODE_ALPHABET = UPPERCASE + LOWERCASE + DIGITS

private const val MAX_ALLOCATION_ATTEMPTS = 20

private val secureRandom: Random by lazy { SecureRandom().asKotlinRandom() }

/**
 * Normaliza un código introducido por el usuario: quita espacios, guiones y cualquier
 * carácter fuera del alfabeto ASCII. **Respeta mayúsculas y minúsculas**, porque forman
 * parte del código.
 */
fun normalizeInviteCode(raw: String): String =
    raw.substringAfterLast(" en KADAI con el código ")
        .filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }

/**
 * Genera un código aleatorio con al menos una mayúscula, una minúscula y un número.
 * Usa [SecureRandom] por defecto: el código es la única llave para entrar en el grupo.
 */
fun generateInviteCode(random: Random = secureRandom): String {
    while (true) {
        val code = (1..INVITE_CODE_LENGTH)
            .map { INVITE_CODE_ALPHABET[random.nextInt(INVITE_CODE_ALPHABET.length)] }
            .joinToString("")
        if (isStrongInviteCode(code)) return code
    }
}

/** `true` si [code] tiene el formato de los códigos nuevos. */
fun isStrongInviteCode(code: String): Boolean =
    code.length == INVITE_CODE_LENGTH &&
        code.all { it in INVITE_CODE_ALPHABET } &&
        code.any { it in UPPERCASE } &&
        code.any { it in LOWERCASE } &&
        code.any { it in DIGITS }

/**
 * Reserva un código libre. Una colisión es prácticamente imposible, pero se comprueba
 * con [isAvailable] y se reintenta antes de rendirse.
 */
suspend fun allocateInviteCode(
    random: Random = secureRandom,
    isAvailable: suspend (String) -> Boolean
): String {
    repeat(MAX_ALLOCATION_ATTEMPTS) {
        val candidate = generateInviteCode(random)
        if (isAvailable(candidate)) return candidate
    }
    error("No se pudo generar un código de invitación. Inténtalo de nuevo.")
}

/**
 * Códigos que hay que buscar para lo que escribe el usuario: el código exacto y, por
 * compatibilidad con los grupos antiguos (códigos en mayúsculas sacados del nombre), su
 * versión en mayúsculas. Un código nuevo siempre tiene minúsculas, así que la segunda
 * búsqueda nunca puede coincidir con uno de ellos.
 */
fun inviteCodeLookupCandidates(raw: String): List<String> {
    val code = normalizeInviteCode(raw)
    if (code.length !in 1..16) return emptyList()
    return listOf(code, code.uppercase()).distinct()
}
