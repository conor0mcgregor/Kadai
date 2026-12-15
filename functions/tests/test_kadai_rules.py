"""Pruebas de las reglas del backend. Mismos casos que `ScoreRulesTest.kt`."""

import random
import sys
from datetime import date, datetime, time, timezone
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import kadai_rules as rules  # noqa: E402

MINUTE = 60_000


def test_no_votes_is_valid():
    assert rules.is_proof_valid(0, 0)


def test_half_positive_is_valid_and_less_is_not():
    assert rules.is_proof_valid(2, 2)
    assert not rules.is_proof_valid(1, 2)


def test_position_points_never_negative():
    assert rules.position_points(5, 1) == 40
    assert rules.position_points(5, 5) == 0
    assert rules.position_points(3, 7) == 0


def test_speed_points_by_full_minutes():
    assert rules.speed_points(0, 0) == 100
    assert rules.speed_points(0, 59_999) == 100
    assert rules.speed_points(0, 30 * MINUTE) == 70
    assert rules.speed_points(0, 500 * MINUTE) == 0


def test_group_results_rank_valid_proofs_by_delivery():
    proofs = [
        rules.ClosingProof("p_late", "u2", 20 * MINUTE, 3, 0),
        rules.ClosingProof("p_first", "u1", 5 * MINUTE, 0, 0),
        rules.ClosingProof("p_rejected", "u3", 1 * MINUTE, 0, 3),
    ]
    results = {r.proof_id: r for r in rules.calculate_group_results(proofs, active_members=4, published_at_ms=0)}

    assert results["p_first"].position == 1
    assert results["p_first"].total_points == 100 + 30 + 95
    assert results["p_late"].position == 2
    assert results["p_late"].total_points == 100 + 20 + 80
    assert not results["p_rejected"].is_valid
    assert results["p_rejected"].total_points == 0


def test_group_results_are_idempotent():
    proofs = [rules.ClosingProof("a", "u1", 1, 0, 0), rules.ClosingProof("b", "u2", 1, 0, 0)]
    first = rules.calculate_group_results(proofs, 2, 0)
    second = rules.calculate_group_results(list(reversed(proofs)), 2, 0)
    assert sorted(first, key=lambda r: r.proof_id) == sorted(second, key=lambda r: r.proof_id)


def test_publish_time_is_inside_window():
    rng = random.Random(7)
    for _ in range(200):
        moment = rules.random_publish_time(date(2026, 3, 29), rng)  # cambio de hora en Europa
        local = moment.astimezone(rules.MADRID).time()
        assert time(8, 0) <= local <= time(17, 0)


def test_next_publish_time_is_next_madrid_day():
    now = datetime(2026, 12, 8, 23, 30, tzinfo=timezone.utc)  # 00:30 del día 9 en Madrid
    moment = rules.next_publish_time(now, random.Random(1))
    assert moment.astimezone(rules.MADRID).date() == date(2026, 12, 10)


def test_pick_challenge_avoids_recent_ones():
    rng = random.Random(3)
    assert rules.pick_challenge(["a", "b", "c"], ["a", "b"], rng) == "c"
    assert rules.pick_challenge(["a"], ["a"], rng) == "a"
    assert rules.pick_challenge([], [], rng) is None


def test_streak():
    assert rules.next_streak(4, True) == 5
    assert rules.next_streak(4, False) == 0


def test_reminder_only_in_the_last_hours_and_once():
    closes = datetime(2026, 12, 15, 16, 0, tzinfo=timezone.utc)
    assert not rules.should_send_reminder(datetime(2026, 12, 15, 13, 59, tzinfo=timezone.utc), closes, False)
    assert rules.should_send_reminder(datetime(2026, 12, 15, 14, 0, tzinfo=timezone.utc), closes, False)
    assert rules.should_send_reminder(datetime(2026, 12, 15, 15, 59, tzinfo=timezone.utc), closes, False)
    assert not rules.should_send_reminder(datetime(2026, 12, 15, 16, 0, tzinfo=timezone.utc), closes, False)
    assert not rules.should_send_reminder(datetime(2026, 12, 15, 15, 0, tzinfo=timezone.utc), closes, True)
    assert not rules.should_send_reminder(datetime(2026, 12, 15, 15, 0, tzinfo=timezone.utc), None, False)


def test_result_message_is_personal():
    winner = rules.ProofResult("p1", "u1", True, 1, 100, 20, 50)
    rejected = rules.ProofResult("p2", "u2", False, None, 0, 0, 0)
    assert rules.result_message(winner) == "🥇 Has quedado 1º y sumas 170 puntos."
    assert "no validó" in rules.result_message(rejected)
    assert "No entregaste" in rules.result_message(None)


def test_every_notification_kind_has_a_channel():
    for kind in ["NEW_CHALLENGE", "CHALLENGE_REMINDER", "NEW_PROOF", "MEMBER_JOINED", "PROOF_VOTED"]:
        assert rules.channel_for(kind) in {rules.CHANNEL_CHALLENGES, rules.CHANNEL_GROUPS, rules.CHANNEL_SOCIAL}
    assert rules.channel_for("DESCONOCIDO") == rules.CHANNEL_GROUPS
