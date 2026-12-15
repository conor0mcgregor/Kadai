"""Cloud Functions de KADAI (Python, 2.ª generación).

Automatizaciones que no pueden depender de que un usuario tenga la app abierta (doc §11):

- `daily_scheduler`: cada 5 minutos comprueba si toca publicar el reto del día. La hora
  es aleatoria entre las 08:00 y las 17:00 (Madrid) y se decide al publicar el anterior.
- Al publicar se cierra el reto previo: validación (regla del 50 %), posiciones,
  puntos y rachas. Todo usa identificadores deterministas para ser idempotente.
- Disparadores de Firestore que crean notificaciones internas y envían push (FCM).
- `publish_now` (solo administradores, para la demo) y `delete_account` (borrado de cuenta).

Las reglas puras están en `kadai_rules.py` y se prueban con pytest.
"""

from __future__ import annotations

import os
import random
from datetime import datetime, timezone

from firebase_admin import auth, firestore, initialize_app, messaging, storage
from firebase_functions import firestore_fn, https_fn, logger, scheduler_fn
from firebase_functions.options import set_global_options
from google.api_core.exceptions import AlreadyExists
from google.cloud.firestore_v1 import FieldFilter

import kadai_rules as rules
from catalog import SEED_CHALLENGES

REGION = "europe-west1"  # Firestore está en eur3: los disparadores deben ir en europe-west1.
DAILY_TOPIC = "daily-challenge"
RECENT_CHALLENGES_TO_AVOID = 14
# En el Emulator Suite no se envían push reales: FCM no tiene emulador y llegarían a
# dispositivos de producción.
PUSH_ENABLED = os.environ.get("FUNCTIONS_EMULATOR") != "true"

set_global_options(region=REGION, max_instances=5)
initialize_app()


def db():
    return firestore.client()


def now_utc() -> datetime:
    return datetime.now(timezone.utc)


def to_ms(value) -> int:
    """Marca de tiempo de Firestore (datetime) a milisegundos."""
    return int(value.timestamp() * 1000) if value else 0


# ---------------------------------------------------------------------------
# Notificaciones
# ---------------------------------------------------------------------------


def notify(
    uid: str,
    notification_id: str,
    kind: str,
    title: str,
    body: str,
    related_id: str | None = None,
    group_id: str | None = None,
    push: bool = True,
    tag: str | None = None,
) -> None:
    """Crea la notificación interna (una sola vez gracias al id determinista) y,
    si es nueva y `push` es verdadero, la envía a los dispositivos del usuario.
    `tag` agrupa en la barra de estado avisos repetidos (p. ej. votos a la misma prueba)."""
    ref = db().collection("users").document(uid).collection("notifications").document(notification_id)
    try:
        ref.create(
            {
                "type": kind,
                "title": title,
                "body": body,
                "relatedId": related_id,
                "groupId": group_id,
                "createdAt": firestore.SERVER_TIMESTAMP,
                "readAt": None,
            }
        )
    except AlreadyExists:
        return
    if push and PUSH_ENABLED:
        send_push(
            uid,
            title,
            body,
            {"type": kind, "relatedId": related_id or "", "groupId": group_id or ""},
            tag=tag or notification_id,
        )


def android_config(kind: str, tag: str) -> messaging.AndroidConfig:
    """Prioridad alta, canal según la categoría del aviso e icono y color de la marca.

    Con la app en segundo plano Android muestra la notificación por sí mismo con estos
    datos; al tocarla abre `MainActivity` con `data` como extras (navegación directa).
    Un mismo `tag` sustituye la notificación anterior en lugar de apilar otra.
    """
    return messaging.AndroidConfig(
        priority="high",
        notification=messaging.AndroidNotification(
            channel_id=rules.channel_for(kind),
            icon="ic_notification",
            color="#7C3AED",
            tag=tag,
        ),
    )


def send_push(uid: str, title: str, body: str, data: dict[str, str], tag: str) -> None:
    devices = db().collection("users").document(uid).collection("devices")
    tokens = [doc.id for doc in devices.stream()]
    if not tokens:
        return
    message = messaging.MulticastMessage(
        tokens=tokens,
        notification=messaging.Notification(title=title, body=body),
        data=data,
        android=android_config(data["type"], tag),
    )
    try:
        response = messaging.send_each_for_multicast(message)
    except Exception as error:  # noqa: BLE001 - un fallo de FCM no debe romper la operación
        logger.warn(f"FCM falló para {uid}: {error}")
        return
    # Limpia los tokens caducados para no seguir intentándolo.
    for token, result in zip(tokens, response.responses):
        if not result.success and isinstance(result.exception, messaging.UnregisteredError):
            devices.document(token).delete()


def username_of(uid: str) -> str:
    snapshot = db().collection("users").document(uid).get()
    return (snapshot.get("username") if snapshot.exists else None) or "Alguien"


# ---------------------------------------------------------------------------
# Catálogo y publicación diaria
# ---------------------------------------------------------------------------


def ensure_catalog() -> None:
    """Carga el catálogo inicial si todavía no hay retos."""
    challenges = db().collection("challenges")
    if next(iter(challenges.limit(1).stream()), None) is not None:
        return
    batch = db().batch()
    for challenge_id, title, description, category in SEED_CHALLENGES:
        batch.set(
            challenges.document(challenge_id),
            {
                "title": title,
                "description": description,
                "category": category,
                "createdBy": "kadai",
                "status": "APPROVED",
                "createdAt": firestore.SERVER_TIMESTAMP,
            },
        )
    batch.commit()
    logger.info("Catálogo inicial cargado")


def choose_challenge(rng: random.Random) -> str | None:
    approved = [
        doc.id
        for doc in db().collection("challenges").where(filter=FieldFilter("status", "==", "APPROVED")).stream()
    ]
    recent = [
        doc.get("challengeId")
        for doc in db()
        .collection("dailyChallenges")
        .order_by("publishedAt", direction=firestore.Query.DESCENDING)
        .limit(RECENT_CHALLENGES_TO_AVOID)
        .stream()
    ]
    return rules.pick_challenge(approved, recent, rng)


def free_daily_id(now: datetime) -> str:
    """`AAAA-MM-DD`; si ya existe (publicación manual de la demo) añade `-2`, `-3`…"""
    base = rules.daily_id_for(rules.madrid_today(now))
    candidate, suffix = base, 2
    while db().collection("dailyChallenges").document(candidate).get().exists:
        candidate = f"{base}-{suffix}"
        suffix += 1
    return candidate


def publish_daily(now: datetime, next_at: datetime, rng: random.Random) -> str | None:
    """Cierra los retos abiertos y publica uno nuevo que dura hasta `next_at`, la hora
    ya fijada para la siguiente publicación. Devuelve su identificador."""
    ensure_catalog()
    challenge_id = choose_challenge(rng)
    if challenge_id is None:
        logger.error("No hay retos aprobados en el catálogo")
        return None

    for open_daily in db().collection("dailyChallenges").where(filter=FieldFilter("status", "==", "OPEN")).stream():
        close_daily(open_daily.id)

    daily_id = free_daily_id(now)
    db().collection("dailyChallenges").document(daily_id).create(
        {
            "challengeId": challenge_id,
            "publishedAt": firestore.SERVER_TIMESTAMP,
            # El reto dura hasta que se publique el siguiente, cuya hora ya queda fijada.
            "closesAt": next_at,
            "status": "OPEN",
        }
    )
    db().collection("config").document("schedule").set({"nextPublishAt": next_at, "lastDailyId": daily_id}, merge=True)

    challenge = db().collection("challenges").document(challenge_id).get()
    title = challenge.get("title") if challenge.exists else "Nuevo reto"
    announce_daily(daily_id, title)
    logger.info(f"Publicado {daily_id} con el reto {challenge_id}; siguiente: {next_at.isoformat()}")
    return daily_id


def announce_daily(daily_id: str, challenge_title: str) -> None:
    """Notificación interna para cada usuario y un único push al tema del reto diario."""
    title = "¡Nuevo reto del día!"
    for user in db().collection("users").stream():
        notify(user.id, f"daily_{daily_id}", "NEW_CHALLENGE", title, challenge_title, related_id=daily_id, push=False)
    if not PUSH_ENABLED:
        return
    try:
        messaging.send(
            messaging.Message(
                topic=DAILY_TOPIC,
                notification=messaging.Notification(title=title, body=challenge_title),
                data={"type": "NEW_CHALLENGE", "relatedId": daily_id, "groupId": ""},
                android=android_config("NEW_CHALLENGE", f"daily_{daily_id}"),
            )
        )
    except Exception as error:  # noqa: BLE001
        logger.warn(f"No se pudo enviar el push del reto: {error}")


def send_closing_reminders(now: datetime) -> None:
    """Avisa a quien aún no ha entregado prueba cuando quedan menos de 2 h para el cierre.

    Se marca `reminderSentAt` en el reto antes de enviar, así cada ejecución del
    planificador (cada 5 minutos) no vuelve a recorrer los usuarios. El id determinista
    de la notificación evita duplicados aunque dos ejecuciones coincidan.
    """
    open_dailies = db().collection("dailyChallenges").where(filter=FieldFilter("status", "==", "OPEN")).stream()
    for daily in open_dailies:
        data = daily.to_dict() or {}
        if not rules.should_send_reminder(now, data.get("closesAt"), data.get("reminderSentAt") is not None):
            continue
        daily.reference.update({"reminderSentAt": firestore.SERVER_TIMESTAMP})
        done = {
            proof.get("userId")
            for proof in db().collection("proofs").where(filter=FieldFilter("dailyChallengeId", "==", daily.id)).stream()
        }
        challenge = db().collection("challenges").document(data.get("challengeId") or "-").get()
        title = challenge.get("title") if challenge.exists else "el reto de hoy"
        for user in db().collection("users").stream():
            if user.id in done:
                continue
            notify(
                user.id,
                f"reminder_{daily.id}",
                "CHALLENGE_REMINDER",
                "⏰ Quedan menos de 2 horas",
                f"Aún no has subido tu prueba de «{title}». ¡Que no se te escape!",
                related_id=daily.id,
            )


# ---------------------------------------------------------------------------
# Cierre del reto: validación, puntuación y rachas (doc §11.2)
# ---------------------------------------------------------------------------


def close_daily(daily_id: str) -> None:
    daily_ref = db().collection("dailyChallenges").document(daily_id)
    daily = daily_ref.get()
    if not daily.exists:
        return
    published_ms = to_ms(daily.get("publishedAt"))

    # 1. Bloquea entregas y votos: las reglas solo los permiten con el reto abierto.
    daily_ref.update({"status": "CLOSED", "closedAt": firestore.SERVER_TIMESTAMP})

    # 2. Resultados de cada grupo, de forma independiente (doc §5.2).
    for group in db().collection("groups").where(filter=FieldFilter("status", "==", "ACTIVE")).stream():
        close_group(group, daily_id, published_ms)

    # 3. Rachas: suman si el usuario entregó prueba, se reinician si no.
    update_streaks(daily_id)
    logger.info(f"Cerrado {daily_id}")


def close_group(group, daily_id: str, published_ms: int) -> None:
    group_ref = group.reference
    member_ids: list[str] = group.get("memberIds") or []
    proofs = list(group_ref.collection("proofs").where(filter=FieldFilter("dailyChallengeId", "==", daily_id)).stream())
    if not proofs:
        return

    proof_ids = {proof.id for proof in proofs}
    tally: dict[str, list[int]] = {proof_id: [0, 0] for proof_id in proof_ids}
    for vote in group_ref.collection("votes").stream():
        proof_id = vote.get("proofId")
        if proof_id in tally:
            tally[proof_id][0 if vote.get("isPositive") else 1] += 1

    closing = [
        rules.ClosingProof(
            proof_id=proof.id,
            user_id=proof.get("userId"),
            delivered_at_ms=to_ms(proof.get("updatedAt")),
            positive_votes=tally[proof.id][0],
            negative_votes=tally[proof.id][1],
        )
        for proof in proofs
    ]
    results = rules.calculate_group_results(closing, active_members=len(member_ids), published_at_ms=published_ms)

    batch = db().batch()
    for result in results:
        votes = tally[result.proof_id]
        batch.set(
            group_ref.collection("validations").document(result.proof_id),
            {
                "status": "CLOSED",
                "positiveVotes": votes[0],
                "negativeVotes": votes[1],
                "isValid": result.is_valid,
                "position": result.position,
                "closedAt": firestore.SERVER_TIMESTAMP,
            },
        )
        batch.set(
            group_ref.collection("scores").document(f"{daily_id}_{result.user_id}"),
            {
                "userId": result.user_id,
                "dailyChallengeId": daily_id,
                "completionPoints": result.completion_points,
                "positionPoints": result.position_points,
                "timePoints": result.speed_points,
                "totalPoints": result.total_points,
                "calculatedAt": firestore.SERVER_TIMESTAMP,
            },
        )
    batch.commit()

    group_name = group.get("name") or "tu grupo"
    by_user = {result.user_id: result for result in results}
    for uid in member_ids:
        notify(
            uid,
            f"closed_{daily_id}_{group.id}",
            "RANKING_UPDATED",
            f"🏆 Resultados en {group_name}",
            rules.result_message(by_user.get(uid)),
            related_id=group.id,
            group_id=group.id,
        )


def update_streaks(daily_id: str) -> None:
    completed = {
        proof.get("userId")
        for proof in db().collection("proofs").where(filter=FieldFilter("dailyChallengeId", "==", daily_id)).stream()
    }
    for user in db().collection("users").stream():
        data = user.to_dict() or {}
        if data.get("lastStreakDailyId") == daily_id:
            continue  # Ya actualizada: el cierre es idempotente.
        user.reference.update(
            {
                "streak": rules.next_streak(int(data.get("streak") or 0), user.id in completed),
                "lastStreakDailyId": daily_id,
            }
        )


# ---------------------------------------------------------------------------
# Funciones desplegadas
# ---------------------------------------------------------------------------


@scheduler_fn.on_schedule(schedule="every 5 minutes", timezone=rules.MADRID)
def daily_scheduler(event: scheduler_fn.ScheduledEvent) -> None:
    """Publica el reto cuando llega la hora aleatoria guardada en `config/schedule`.

    La primera ejecución (sin configuración) publica de inmediato para arrancar el ciclo.
    """
    now = now_utc()
    rng = random.Random()
    config_ref = db().collection("config").document("schedule")
    following = rules.next_publish_time(now, rng)

    @firestore.transactional
    def claim(transaction) -> bool:
        snapshot = config_ref.get(transaction=transaction)
        scheduled = snapshot.get("nextPublishAt") if snapshot.exists else None
        if scheduled is not None and now < scheduled:
            return False
        # Mueve la siguiente hora antes de publicar: dos ejecuciones simultáneas no
        # pueden reclamar la misma publicación.
        transaction.set(config_ref, {"nextPublishAt": following}, merge=True)
        return True

    if claim(db().transaction()):
        publish_daily(now, following, rng)
    else:
        send_closing_reminders(now)


@https_fn.on_call()
def publish_now(req: https_fn.CallableRequest) -> dict:
    """Publica un reto inmediatamente (solo administradores de la app; útil en la demo).

    El nuevo reto dura hasta la próxima publicación programada, que no cambia.
    """
    if req.auth is None or not db().collection("admins").document(req.auth.uid).get().exists:
        raise https_fn.HttpsError(https_fn.FunctionsErrorCode.PERMISSION_DENIED, "Solo para administradores.")
    now = now_utc()
    rng = random.Random()
    config_ref = db().collection("config").document("schedule")
    snapshot = config_ref.get()
    scheduled = snapshot.get("nextPublishAt") if snapshot.exists else None
    next_at = scheduled if scheduled is not None and scheduled > now else rules.next_publish_time(now, rng)
    config_ref.set({"nextPublishAt": next_at}, merge=True)
    daily_id = publish_daily(now, next_at, rng)
    if daily_id is None:
        raise https_fn.HttpsError(https_fn.FunctionsErrorCode.FAILED_PRECONDITION, "No hay retos aprobados.")
    return {"dailyChallengeId": daily_id}


def delete_user_files(uid: str) -> None:
    """Borra la foto de perfil. Los archivos de pruebas compartidas se conservan con el historial."""
    try:
        for blob in storage.bucket().list_blobs(prefix=f"users/{uid}/"):
            blob.delete()
    except Exception as error:  # noqa: BLE001 - un fallo aquí no debe impedir borrar la cuenta.
        logger.warn(f"No se pudieron borrar los archivos de {uid}: {error}")


@https_fn.on_call()
def delete_account(req: https_fn.CallableRequest) -> dict:
    """Borra la cuenta del usuario que llama (RF-04).

    Conserva el historial de los grupos (pruebas compartidas, votos y puntos), marca sus
    membresías como inactivas, cede la administración de sus grupos al miembro más
    antiguo (o los archiva si se quedan vacíos) y borra su perfil, sus datos privados y su
    foto de perfil.
    """
    if req.auth is None:
        raise https_fn.HttpsError(https_fn.FunctionsErrorCode.UNAUTHENTICATED, "Inicia sesión primero.")
    uid = req.auth.uid
    client = db()

    for group in client.collection("groups").where(filter=FieldFilter("memberIds", "array_contains", uid)).stream():
        remaining = [member for member in (group.get("memberIds") or []) if member != uid]
        update: dict = {"memberIds": remaining, "memberCount": len(remaining)}
        if group.get("adminId") == uid:
            if remaining:
                members = group.reference.collection("members")
                heir = min(
                    (members.document(member).get() for member in remaining),
                    key=lambda snapshot: to_ms(snapshot.get("joinedAt")) if snapshot.exists else 0,
                )
                update["adminId"] = heir.id
                members.document(heir.id).update({"role": "ADMIN"})
            else:
                update["status"] = "ARCHIVED"
                code = group.get("inviteCode")
                if code:
                    client.collection("inviteCodes").document(code).delete()
        group.reference.update(update)
        group.reference.collection("members").document(uid).set(
            {"status": "INACTIVE", "leftAt": firestore.SERVER_TIMESTAMP}, merge=True
        )

    for proof in client.collection("proofs").where(filter=FieldFilter("userId", "==", uid)).stream():
        proof.reference.delete()
    client.recursive_delete(client.collection("users").document(uid))
    client.collection("admins").document(uid).delete()
    delete_user_files(uid)
    auth.delete_user(uid)
    logger.info(f"Cuenta eliminada: {uid}")
    return {"deleted": True}


@firestore_fn.on_document_created(document="groups/{groupId}/proofs/{proofId}")
def on_group_proof_created(event: firestore_fn.Event[firestore_fn.DocumentSnapshot | None]) -> None:
    """Avisa al resto del grupo cuando un miembro entrega su prueba (la primera vez)."""
    if event.data is None:
        return
    group_id = event.params["groupId"]
    proof_id = event.params["proofId"]
    author = event.data.get("userId")
    group = db().collection("groups").document(group_id).get()
    if not group.exists:
        return
    name = username_of(author)
    for uid in group.get("memberIds") or []:
        if uid != author:
            notify(
                uid,
                f"proof_{group_id}_{proof_id}",
                "NEW_PROOF",
                f"📸 {name} ha subido su prueba",
                f"Ya ha completado el reto en {group.get('name')}. ¡Entra a votarla!",
                related_id=proof_id,
                group_id=group_id,
            )


REACTION_EMOJI = {"FIRE": "🔥", "CLAP": "👏", "ROCKET": "🚀", "HEART": "❤️", "LAUGH": "😂"}


@firestore_fn.on_document_created(document="groups/{groupId}/proofs/{proofId}/reactions/{reactionId}")
def on_reaction_created(event: firestore_fn.Event[firestore_fn.DocumentSnapshot | None]) -> None:
    if event.data is None:
        return
    group_id, proof_id = event.params["groupId"], event.params["proofId"]
    reactor = event.data.get("userId")
    proof = db().collection("groups").document(group_id).collection("proofs").document(proof_id).get()
    if not proof.exists or proof.get("userId") == reactor:
        return
    emoji = REACTION_EMOJI.get(event.data.get("type"), "")
    notify(
        proof.get("userId"),
        f"reaction_{group_id}_{proof_id}_{event.params['reactionId']}",
        "REACTION_RECEIVED",
        f"{username_of(reactor)} reaccionó a tu prueba",
        f"{emoji} a tu prueba de hoy",
        related_id=proof_id,
        group_id=group_id,
        tag=f"reaction_{group_id}_{proof_id}",
    )


@firestore_fn.on_document_created(document="groups/{groupId}/votes/{voteId}")
def on_vote_created(event: firestore_fn.Event[firestore_fn.DocumentSnapshot | None]) -> None:
    """Avisa al autor de que su prueba ha recibido un voto (sin revelar el sentido)."""
    if event.data is None:
        return
    group_id = event.params["groupId"]
    proof_id = event.data.get("proofId")
    proof = db().collection("groups").document(group_id).collection("proofs").document(proof_id).get()
    if not proof.exists:
        return
    notify(
        proof.get("userId"),
        f"vote_{group_id}_{event.params['voteId']}",
        "PROOF_VOTED",
        "Han votado tu prueba",
        "Un miembro de tu grupo ha valorado tu prueba.",
        related_id=proof_id,
        group_id=group_id,
        # Varios votos a la misma prueba sustituyen la notificación en vez de apilarse.
        tag=f"vote_{group_id}_{proof_id}",
    )


@firestore_fn.on_document_written(document="groups/{groupId}/members/{memberId}")
def on_member_joined(event: firestore_fn.Event[firestore_fn.Change[firestore_fn.DocumentSnapshot | None]]) -> None:
    """Avisa al grupo cuando alguien entra con el código de invitación (o vuelve a entrar).

    El alta del administrador al crear el grupo no avisa: no hay nadie más todavía.
    """
    after = event.data.after if event.data else None
    if after is None or not after.exists:
        return
    before = event.data.before
    was_active = before is not None and before.exists and before.get("status") == "ACTIVE"
    if was_active or after.get("status") != "ACTIVE" or after.get("role") != "MEMBER":
        return
    group_id, member_id = event.params["groupId"], event.params["memberId"]
    group = db().collection("groups").document(group_id).get()
    if not group.exists:
        return
    name = username_of(member_id)
    joined_ms = to_ms(after.get("joinedAt"))
    for uid in group.get("memberIds") or []:
        if uid != member_id:
            notify(
                uid,
                f"joined_{group_id}_{member_id}_{joined_ms}",
                "MEMBER_JOINED",
                f"👋 {name} se ha unido a {group.get('name')}",
                "Ya puede ver vuestras pruebas y competir en el ranking del grupo.",
                related_id=group_id,
                group_id=group_id,
            )
