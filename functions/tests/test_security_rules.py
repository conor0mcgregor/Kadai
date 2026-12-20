r"""Pruebas de las reglas de Firestore contra el emulador (T-18).

Se ejecutan solo cuando hay un emulador de Firestore disponible:

    firebase emulators:exec --only firestore --project demo-kadai-rules \
        "functions\venv\Scripts\python.exe -m pytest functions/tests/test_security_rules.py -q"

(En Windows la ruta del intérprete va con barras invertidas porque la ejecuta cmd.exe.)

`emulators:exec` define FIRESTORE_EMULATOR_HOST; sin esa variable el módulo se omite.
El emulador acepta tokens sin firmar, así que cada usuario se simula con su `uid`.
"""

import base64
import json
import os

import pytest
import requests

HOST = os.environ.get("FIRESTORE_EMULATOR_HOST")
pytestmark = pytest.mark.skipif(not HOST, reason="Necesita el emulador de Firestore")

PROJECT = os.environ.get("GCLOUD_PROJECT", "demo-kadai-rules")
DB = f"projects/{PROJECT}/databases/(default)"
BASE = f"http://{HOST}/v1/{DB}/documents"
OPEN_DAILY = "2026-12-08"
CLOSED_DAILY = "2026-12-07"


def _b64(data: dict) -> str:
    return base64.urlsafe_b64encode(json.dumps(data).encode()).decode().rstrip("=")


def auth(uid, provider="password"):
    if uid is None:
        return {}
    if uid == "owner":  # Omite las reglas: solo para preparar datos.
        return {"Authorization": "Bearer owner"}
    payload = {
        "sub": uid, "user_id": uid, "aud": PROJECT, "iss": f"https://securetoken.google.com/{PROJECT}",
        "iat": 1, "exp": 9999999999, "auth_time": 1, "firebase": {"sign_in_provider": provider},
    }
    return {"Authorization": f"Bearer {_b64({'alg': 'none', 'typ': 'JWT'})}.{_b64(payload)}."}


def value(v):
    if v is None:
        return {"nullValue": None}
    if isinstance(v, bool):
        return {"booleanValue": v}
    if isinstance(v, int):
        return {"integerValue": str(v)}
    if isinstance(v, list):
        return {"arrayValue": {"values": [value(x) for x in v]}}
    return {"stringValue": v}


def fields(data):
    return {k: value(v) for k, v in data.items()}


def put(path, data, uid="owner"):
    return requests.patch(f"{BASE}/{path}", json={"fields": fields(data)}, headers=auth(uid))


def get(path, uid):
    return requests.get(f"{BASE}/{path}", headers=auth(uid))


def create_with_server_time(path, data, time_fields, uid, provider="password"):
    """Crea un documento con marcas de tiempo del servidor, como hace el SDK."""
    write = {
        "update": {"name": f"{DB}/documents/{path}", "fields": fields(data)},
        "updateTransforms": [{"fieldPath": f, "setToServerValue": "REQUEST_TIME"} for f in time_fields],
        "currentDocument": {"exists": False},
    }
    return requests.post(f"{BASE}:commit", json={"writes": [write]}, headers=auth(uid, provider))


def vote(proof_id, uid, vote_id=None):
    return create_with_server_time(
        f"groups/g1/votes/{vote_id or proof_id + '_' + uid}",
        {"proofId": proof_id, "userId": uid, "isPositive": True},
        ["createdAt", "updatedAt"],
        uid,
    )


@pytest.fixture(autouse=True)
def seed():
    requests.delete(f"http://{HOST}/emulator/v1/{DB}/documents")
    put("users/alice", {"username": "Alice"})
    put(f"dailyChallenges/{OPEN_DAILY}", {"status": "OPEN", "challengeId": "c1"})
    put(f"dailyChallenges/{CLOSED_DAILY}", {"status": "CLOSED", "challengeId": "c0"})
    put("groups/g1", {"name": "Pandilla", "adminId": "alice", "memberIds": ["alice", "bob"], "memberCount": 2})
    put("groups/g1/proofs/p_alice", {"userId": "alice", "dailyChallengeId": OPEN_DAILY})
    put("groups/g1/proofs/p_old", {"userId": "alice", "dailyChallengeId": CLOSED_DAILY})
    put(f"proofs/{OPEN_DAILY}_alice", {"userId": "alice", "dailyChallengeId": OPEN_DAILY})


def test_anonymous_users_cannot_read_profiles():
    assert get("users/alice", None).status_code == 403
    assert get("users/alice", "bob").status_code == 200


def test_only_members_read_group_proofs():
    assert get("groups/g1/proofs/p_alice", "bob").status_code == 200
    assert get("groups/g1/proofs/p_alice", "carol").status_code == 403


def test_canonical_proof_is_private_to_its_author():
    assert get(f"proofs/{OPEN_DAILY}_alice", "alice").status_code == 200
    assert get(f"proofs/{OPEN_DAILY}_alice", "bob").status_code == 403


def test_member_votes_someone_elses_open_proof():
    assert vote("p_alice", "bob").status_code == 200


def test_nobody_votes_their_own_proof():
    assert vote("p_alice", "alice").status_code == 403


def test_votes_are_rejected_once_the_challenge_is_closed():
    assert vote("p_old", "bob").status_code == 403


def test_one_vote_per_user_and_proof():
    # El id del voto debe ser {proofId}_{uid}: no se puede votar dos veces con otro id.
    assert vote("p_alice", "bob", vote_id="otro_id").status_code == 403


def test_non_members_cannot_vote():
    assert vote("p_alice", "carol").status_code == 403


def test_users_cannot_edit_someone_elses_profile():
    assert put("users/alice", {"username": "Hacked"}, uid="bob").status_code == 403


@pytest.mark.parametrize("provider, photo", [("password", None), ("google.com", "https://example.org/avatar.jpg")])
def test_first_login_creates_only_own_public_profile(provider, photo):
    profile = {"username": "María", "photoUrl": photo, "streak": 0}
    assert create_with_server_time("users/carol", profile, ["createdAt"], "bob", provider).status_code == 403
    assert create_with_server_time("users/bob", profile, ["createdAt"], "bob", provider).status_code == 200
    stored = get("users/bob", "bob").json()["fields"]
    assert stored["username"] == value("María")
    assert "timestampValue" in stored["createdAt"]
    assert "email" not in stored


def test_only_the_backend_writes_scores_admins_and_dailies():
    assert put("groups/g1/scores/x_bob", {"userId": "bob", "totalPoints": 999}, uid="bob").status_code == 403
    assert put("admins/bob", {"role": "admin"}, uid="bob").status_code == 403
    assert put(f"dailyChallenges/{OPEN_DAILY}", {"status": "CLOSED"}, uid="alice").status_code == 403


def test_mark_read_batch_handles_legacy_and_current_notices():
    paths = ["users/alice/notifications/n1", "users/alice/notifications/n2"]
    for path, data in zip(paths, [{"title": "Nuevo reto", "readAt": None}, {"title": "Miembro nuevo"}]):
        assert create_with_server_time(path, data, ["createdAt"], "owner").status_code == 200
    writes = [{
        "update": {"name": f"{DB}/documents/{path}"},
        "updateMask": {"fieldPaths": []},
        "updateTransforms": [{"fieldPath": "readAt", "setToServerValue": "REQUEST_TIME"}],
        "currentDocument": {"exists": True},
    } for path in paths]
    url = f"{BASE}:commit"
    assert requests.post(url, json={"writes": writes}, headers=auth("bob")).status_code == 403
    assert requests.post(url, json={"writes": writes}, headers=auth("alice")).status_code == 200
    for path in paths:
        notice = get(path, "alice").json()["fields"]
        assert "timestampValue" in notice["readAt"]
        assert "title" in notice


def test_join_group_with_mixed_case_code():
    code = "Mu6cXe3pRf"
    put(f"inviteCodes/{code}", {"groupId": "g2"})
    put("groups/g2", {"name": "Músicos", "status": "ACTIVE", "adminId": "alice",
                      "memberIds": ["alice"], "memberCount": 1, "inviteCode": code})
    group_id = get(f"inviteCodes/{code}", "bob").json()["fields"]["groupId"]["stringValue"]
    group = f"{DB}/documents/groups/{group_id}"
    membership = {"userId": "bob", "role": "MEMBER", "status": "ACTIVE", "leftAt": None, "inviteCode": code}
    writes = [
        {"update": {"name": f"{group}/members/bob", "fields": fields(membership)},
         "updateTransforms": [{"fieldPath": "joinedAt", "setToServerValue": "REQUEST_TIME"}]},
        {"update": {"name": group}, "updateMask": {"fieldPaths": []},
         "updateTransforms": [{"fieldPath": "memberIds", "appendMissingElements": {"values": [value("bob")]}},
                              {"fieldPath": "memberCount", "increment": value(1)}]},
    ]
    response = requests.post(f"{BASE}:commit", json={"writes": writes}, headers=auth("bob"))
    assert response.status_code == 200, response.text
    assert get(f"groups/{group_id}", "bob").json()["fields"]["memberCount"] == value(2)
