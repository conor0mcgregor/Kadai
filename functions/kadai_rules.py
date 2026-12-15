"""Reglas de negocio puras de KADAI que ejecuta el backend.

Es la misma especificación que `domain/usecase/ScoreRules.kt` y `ProofRules.kt` de la
app (documento §5.4 y §5.5). Se mantiene sin dependencias de Firebase para poder
probarla con pytest (`tests/test_kadai_rules.py`).
"""

from __future__ import annotations

import random
from dataclasses import dataclass
from datetime import date, datetime, time, timedelta
from zoneinfo import ZoneInfo

MADRID = ZoneInfo("Europe/Madrid")

APPROVAL_THRESHOLD = 0.5
COMPLETION_POINTS = 100
POSITION_POINTS_STEP = 10
MAX_SPEED_POINTS = 100

# Ventana de publicación del reto diario (RF-08): entre las 08:00 y las 17:00, hora peninsular.
PUBLISH_WINDOW_START = time(8, 0)
PUBLISH_WINDOW_END = time(17, 0)


# ---------- Validación y puntuación ----------


def is_proof_valid(positive_votes: int, negative_votes: int) -> bool:
    """Válida si al menos el 50 % de los votos emitidos son positivos; sin votos, válida."""
    positive = max(positive_votes, 0)
    negative = max(negative_votes, 0)
    emitted = positive + negative
    if emitted == 0:
        return True
    return positive / emitted >= APPROVAL_THRESHOLD


def position_points(active_members: int, position: int) -> int:
    """`P_posicion = 10 × (N − R)`, nunca negativo. `position` empieza en 1."""
    if position < 1:
        raise ValueError("La posición empieza en 1")
    return max(POSITION_POINTS_STEP * (active_members - position), 0)


def speed_points(published_at_ms: int, delivered_at_ms: int) -> int:
    """`P_tiempo = max(100 − minutos completos, 0)`."""
    minutes = max(delivered_at_ms - published_at_ms, 0) // 60_000
    return max(MAX_SPEED_POINTS - minutes, 0)


@dataclass(frozen=True)
class ClosingProof:
    proof_id: str
    user_id: str
    delivered_at_ms: int
    positive_votes: int
    negative_votes: int


@dataclass(frozen=True)
class ProofResult:
    proof_id: str
    user_id: str
    is_valid: bool
    position: int | None
    completion_points: int
    position_points: int
    speed_points: int

    @property
    def total_points(self) -> int:
        return self.completion_points + self.position_points + self.speed_points


def calculate_group_results(
    proofs: list[ClosingProof], active_members: int, published_at_ms: int
) -> list[ProofResult]:
    """Resultados de un grupo al cerrar un reto. Función pura e idempotente.

    Solo las pruebas válidas compiten por posición, ordenadas por hora de entrega
    (la última versión antes del cierre, D-02) y desempatadas por identificador.
    """
    valid = [p for p in proofs if is_proof_valid(p.positive_votes, p.negative_votes)]
    rejected = [p for p in proofs if not is_proof_valid(p.positive_votes, p.negative_votes)]
    ranked = sorted(valid, key=lambda p: (p.delivered_at_ms, p.proof_id))
    members = max(active_members, len(valid))
    results = [
        ProofResult(
            proof_id=p.proof_id,
            user_id=p.user_id,
            is_valid=True,
            position=index + 1,
            completion_points=COMPLETION_POINTS,
            position_points=position_points(members, index + 1),
            speed_points=speed_points(published_at_ms, p.delivered_at_ms),
        )
        for index, p in enumerate(ranked)
    ]
    results += [ProofResult(p.proof_id, p.user_id, False, None, 0, 0, 0) for p in rejected]
    return results


# ---------- Calendario de publicación ----------


def daily_id_for(day: date) -> str:
    """Identificador de la publicación diaria: la fecha `AAAA-MM-DD` en Madrid."""
    return day.isoformat()


def madrid_today(now: datetime) -> date:
    return now.astimezone(MADRID).date()


def random_publish_time(day: date, rng: random.Random) -> datetime:
    """Instante aleatorio (al minuto) entre las 08:00 y las 17:00 de `day`, hora de Madrid."""
    start = datetime.combine(day, PUBLISH_WINDOW_START, tzinfo=MADRID)
    end = datetime.combine(day, PUBLISH_WINDOW_END, tzinfo=MADRID)
    window_minutes = int((end - start).total_seconds() // 60)
    return start + timedelta(minutes=rng.randint(0, window_minutes))


def next_publish_time(now: datetime, rng: random.Random) -> datetime:
    """Hora de la próxima publicación: un momento aleatorio del día siguiente.

    También es la hora de cierre del reto que se publica ahora, porque el periodo de un
    reto termina cuando se publica el siguiente (doc §5.1).
    """
    return random_publish_time(madrid_today(now) + timedelta(days=1), rng)


def pick_challenge(approved_ids: list[str], recent_ids: list[str], rng: random.Random) -> str | None:
    """Elige un reto aprobado al azar, evitando los usados recientemente si es posible."""
    if not approved_ids:
        return None
    fresh = [challenge for challenge in approved_ids if challenge not in set(recent_ids)]
    return rng.choice(sorted(fresh or approved_ids))


def next_streak(current: int, completed: bool) -> int:
    """La racha suma uno si el usuario entregó prueba y se reinicia si no."""
    return current + 1 if completed else 0


# ---------- Notificaciones ----------

# Antelación del recordatorio para quien aún no ha entregado su prueba.
REMINDER_BEFORE_CLOSE = timedelta(hours=2)

# Canales de Android (deben existir en `KadaiMessagingService`): el usuario puede
# silenciar cada categoría por separado desde los ajustes del sistema.
CHANNEL_CHALLENGES = "kadai_challenges"
CHANNEL_GROUPS = "kadai_groups"
CHANNEL_SOCIAL = "kadai_social"

NOTIFICATION_CHANNELS = {
    "NEW_CHALLENGE": CHANNEL_CHALLENGES,
    "CHALLENGE_REMINDER": CHANNEL_CHALLENGES,
    "CHALLENGE_CLOSED": CHANNEL_CHALLENGES,
    "RANKING_UPDATED": CHANNEL_CHALLENGES,
    "NEW_PROOF": CHANNEL_GROUPS,
    "MEMBER_JOINED": CHANNEL_GROUPS,
    "GROUP_INVITATION": CHANNEL_GROUPS,
    "PROOF_VOTED": CHANNEL_SOCIAL,
    "REACTION_RECEIVED": CHANNEL_SOCIAL,
}


def channel_for(kind: str) -> str:
    return NOTIFICATION_CHANNELS.get(kind, CHANNEL_GROUPS)


def should_send_reminder(now: datetime, closes_at: datetime | None, already_sent: bool) -> bool:
    """El recordatorio sale una sola vez, dentro de las últimas horas antes del cierre."""
    if already_sent or closes_at is None:
        return False
    return closes_at - REMINDER_BEFORE_CLOSE <= now < closes_at


def result_message(result: ProofResult | None) -> str:
    """Texto personal del aviso de resultados de un grupo."""
    if result is None:
        return "No entregaste prueba esta vez. ¡Mañana hay otro reto!"
    if not result.is_valid:
        return "El grupo no validó tu prueba, así que esta vez no suma puntos."
    medal = {1: "🥇 ", 2: "🥈 ", 3: "🥉 "}.get(result.position or 0, "")
    return f"{medal}Has quedado {result.position}º y sumas {result.total_points} puntos."
