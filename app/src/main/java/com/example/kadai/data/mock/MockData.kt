package com.example.kadai.data.mock

import com.example.kadai.domain.model.Challenge
import com.example.kadai.domain.model.ChallengeStatus
import com.example.kadai.domain.model.DailyChallenge
import com.example.kadai.domain.model.DailyChallengeStatus
import com.example.kadai.domain.model.Favorite
import com.example.kadai.domain.model.Group
import com.example.kadai.domain.model.MediaType
import com.example.kadai.domain.model.MemberRole
import com.example.kadai.domain.model.Membership
import com.example.kadai.domain.model.Notification
import com.example.kadai.domain.model.NotificationType
import com.example.kadai.domain.model.Proof
import com.example.kadai.domain.model.Reaction
import com.example.kadai.domain.model.ReactionType
import com.example.kadai.domain.model.User
import com.example.kadai.domain.model.Vote

object MockData {

    private const val MINUTE = 60_000L
    private const val DAY = 1_440 * MINUTE
    private val now = System.currentTimeMillis()
    private val created = now - 30 * DAY

    const val currentUserId = "user_alex"
    const val DEMO_PASSWORD = "kadai123"
    val appAdminIds = setOf(currentUserId)

    private fun user(id: String, name: String, streak: Int) =
        User("user_$id", username = name, email = "$id@kadai.app", streak = streak, createdAt = created)

    val users = listOf(
        user("alex", "Alex García", 2),
        user("maria", "María R.", 2),
        user("carlos", "Carlos M.", 1),
        user("sara", "Sara L.", 1),
        user("jorge", "Jorge P.", 0)
    )

    private fun group(id: String, name: String, description: String, admin: String, code: String) =
        Group(
            groupId = "group_$id", name = name, description = description,
            photoUrl = "res://group_cover_$id", adminId = "user_$admin",
            createdAt = created + DAY, inviteCode = code
        )

    val groups = listOf(
        group("pandilla", "Pandilla", "El grupo de siempre", "alex", "Pk7dRm3xQa"),
        group("uni", "Uni 2024", "Compañeros de universidad", "carlos", "Un9vWq2hTe"),
        group("curro", "Curro Squad", "Los del trabajo", "jorge", "Cr4sYb8kMz"),
        group("musicos", "Músicos", "Ensayos y conciertos", "sara", "Mu6cXe3pRf")
    )

    val memberships = groups.flatMap { group ->
        val members = when (group.groupId) {
            "group_pandilla" -> users.map { it.uid }
            "group_uni" -> listOf("user_carlos", currentUserId, "user_maria")
            "group_curro" -> listOf("user_jorge", currentUserId)
            "group_musicos" -> listOf("user_sara", "user_maria")
            else -> error("Faltan los miembros del grupo")
        }
        members.map { uid ->
            val role = if (uid == group.adminId) MemberRole.ADMIN else MemberRole.MEMBER
            Membership(group.groupId, uid, role, joinedAt = group.createdAt)
        }
    }

    private fun approved(id: String, title: String, description: String) =
        Challenge(id, title, description, "Fotografía", currentUserId, ChallengeStatus.APPROVED, created)

    val challenges = listOf(
        Challenge("proposal_001", "Un ritmo improvisado", "Graba un ritmo usando objetos cotidianos.",
            "Música", "user_maria", createdAt = now - DAY),
        approved("ch_001", "Encuentra tres colores", "Haz una foto en la que destaquen tres colores distintos."),
        approved("ch_002", "Luces y sombras", "Captura un contraste de luz y sombra."),
        approved("ch_003", "El cielo de tu barrio", "Fotografía el cielo desde tu rincón favorito.")
    )

    val activeChallenge = DailyChallenge(
        dailyChallengeId = "daily_001", challengeId = "ch_001",
        publishedAt = now - 60 * MINUTE, closesAt = now + DAY - 60 * MINUTE
    )

    private fun pastDay(id: String, challenge: String, daysAgo: Int): DailyChallenge {
        val start = activeChallenge.publishedAt - daysAgo * DAY
        return DailyChallenge(id, challenge, start, start + DAY, DailyChallengeStatus.CLOSED)
    }

    val challengeHistory = listOf(
        pastDay("daily_prev1", "ch_002", 1),
        pastDay("daily_prev2", "ch_003", 2)
    )

    private fun photo(id: String, daily: DailyChallenge, author: String, asset: String, minute: Int): Proof {
        val time = daily.publishedAt + minute * MINUTE
        return Proof(id, daily.dailyChallengeId, "user_$author", MediaType.PHOTO,
            "res://demo_$asset", time, time)
    }

    val proofs = listOf(
        photo("proof_001", activeChallenge, "maria", "costa", 46),
        photo("proof_002", activeChallenge, "carlos", "cumbres", 28),
        photo("proof_003", activeChallenge, "sara", "ciudad", 12),
        photo("shadow_alex", challengeHistory[0], "alex", "ciudad", 12),
        photo("shadow_maria", challengeHistory[0], "maria", "cumbres", 32),
        photo("shadow_carlos", challengeHistory[0], "carlos", "costa", 45),
        photo("shadow_sara", challengeHistory[0], "sara", "luna", 53),
        photo("sky_alex", challengeHistory[1], "alex", "luna", 23),
        photo("sky_maria", challengeHistory[1], "maria", "ciudad", 34),
        photo("sky_jorge", challengeHistory[1], "jorge", "cumbres", 41)
    )

    private fun vote(proof: String, group: String, voter: String, positive: Boolean, minutesAgo: Int): Vote {
        val time = now - minutesAgo * MINUTE
        return Vote("${proof}_${group}_$voter", proof, "group_$group", "user_$voter", positive, time, time)
    }

    val votes = listOf(
        vote("proof_001", "pandilla", "carlos", true, 9),
        vote("proof_001", "pandilla", "jorge", false, 8),
        vote("proof_002", "uni", "alex", true, 22),
        vote("proof_002", "uni", "maria", true, 19),
        vote("proof_003", "pandilla", "alex", true, 28),
        vote("proof_003", "pandilla", "maria", false, 24),
        vote("shadow_alex", "pandilla", "maria", true, 1400),
        vote("shadow_carlos", "uni", "maria", false, 1380)
    )

    val reactions = listOf(
        Reaction("react_001", "proof_001", "user_sara", ReactionType.FIRE, now - 7 * MINUTE),
        Reaction("react_002", "proof_001", "user_carlos", ReactionType.CLAP, now - 5 * MINUTE)
    )

    val favorites = listOf(Favorite(currentUserId, "proof_003", now - 10 * MINUTE, "group_pandilla"))

    val notifications = users.map { user ->
        Notification("daily_001", user.uid, NotificationType.NEW_CHALLENGE, "¡Nuevo reto del día!",
            challenges.first { it.challengeId == activeChallenge.challengeId }.title,
            activeChallenge.dailyChallengeId, activeChallenge.publishedAt)
    } + listOf(
        Notification("notif_002", currentUserId, NotificationType.NEW_PROOF, "María ha participado",
            "Ya puedes votar su foto en Pandilla.", "proof_001", now - 14 * MINUTE, groupId = "group_pandilla"),
        Notification("notif_003", currentUserId, NotificationType.NEW_PROOF, "Carlos ha participado",
            "Mira su prueba en Uni 2024.", "proof_002", now - 32 * MINUTE, groupId = "group_uni"),
        Notification("notif_004", currentUserId, NotificationType.PROOF_VOTED, "María valoró tu prueba",
            "Tu foto de Luces y sombras recibió un voto positivo.", "shadow_alex", now - 1400 * MINUTE,
            readAt = now - DAY / 2, groupId = "group_pandilla")
    )
}
