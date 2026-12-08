"""담당: 이동은 ④ | 예약 API, 권한, 시간대 잠금 시험."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from threading import Barrier
from urllib.parse import unquote

import pytest


@pytest.fixture
def slots(sql):
    tomorrow = datetime.now(timezone(timedelta(hours=9))).date() + timedelta(days=1)
    rows = sql(
        "SELECT slot_id, doctor_id, start_at FROM time_slot WHERE start_at >= %s ORDER BY start_at, slot_id",
        (tomorrow,),
    )
    first = rows[0]
    same_doctor = [row for row in rows if row["doctor_id"] == first["doctor_id"]]
    other = next(row for row in rows if row["doctor_id"] != first["doctor_id"])
    return first["slot_id"], same_doctor[1]["slot_id"], other["slot_id"]


def _error(response, status, code):
    assert response.status_code == status, response.get_data(as_text=True)
    body = response.get_json()
    assert set(body) == {"error"}
    assert set(body["error"]) == {"code", "message"}
    assert body["error"]["code"] == code and body["error"]["message"]


def _post(client, headers, slot_id, **extra):
    return client.post("/api/reservations", json={"slotId": slot_id, **extra}, headers=headers)


def _availability(client, headers, slot_id):
    return client.get(f"/api/slots/{slot_id}/availability", headers=headers)


def _create(client, headers, slot_id, **extra):
    response = _post(client, headers, slot_id, **extra)
    assert response.status_code == 201, response.get_data(as_text=True)
    return response.get_json()


@pytest.mark.nodb
@pytest.mark.parametrize(("method", "path"), [
    ("GET", "/api/slots/1/availability"),
    ("POST", "/api/reservations"),
    ("GET", "/api/reservations/me"),
    ("GET", "/api/reservations/1/changeable-slots"),
    ("PUT", "/api/reservations/1"),
    ("POST", "/api/reservations/1/cancel"),
])
def test_reservation_routes_require_token(client, method, path):
    _error(client.open(path, method=method), 401, "UNAUTHORIZED")


def test_confirm_and_list_only_my_reservations(client, login, slots):
    slot_id, _, _ = slots
    mine = login(client, "user01")
    other = login(client, "user02")
    available = _availability(client, mine, slot_id)
    assert available.status_code == 200 and available.get_json() == {"available": True}

    reservation = _create(client, mine, slot_id, memberId=2)
    assert set(reservation) == {
        "reservationId", "slotId", "doctorId", "doctorName",
        "departmentName", "startAt", "endAt", "status",
    }
    assert reservation["slotId"] == slot_id and reservation["status"] == "CONFIRMED"
    assert unquote(available.headers["X-Slot-Doctor"]) == reservation["doctorName"]
    assert unquote(available.headers["X-Slot-Department"]) == reservation["departmentName"]
    assert available.headers["X-Slot-Start-At"] == reservation["startAt"]
    assert available.headers["X-Slot-End-At"] == reservation["endAt"]
    assert _availability(client, mine, slot_id).get_json() == {"available": False}
    _error(_post(client, other, slot_id), 409, "SLOT_UNAVAILABLE")
    assert client.get("/api/reservations/me", headers=mine).get_json() == [reservation]
    assert client.get("/api/reservations/me", headers=other).get_json() == []


def test_invalid_missing_and_past_slot(client, login, sql, slots):
    slot_id, _, _ = slots
    headers = login(client, "user01")
    sql(
        "UPDATE time_slot SET start_at = '2000-01-01 09:00:00', end_at = '2000-01-01 09:30:00' "
        "WHERE slot_id = %s",
        (slot_id,),
    )
    assert _availability(client, headers, slot_id).get_json() == {"available": False}
    _error(_post(client, headers, slot_id), 409, "SLOT_UNAVAILABLE")
    _error(_availability(client, headers, 999999), 404, "NOT_FOUND")
    _error(_post(client, headers, 999999), 404, "NOT_FOUND")
    for body in ({}, {"slotId": "1"}, {"slotId": True}, {"slotId": 1.5}, {"slotId": 2**63}):
        _error(client.post("/api/reservations", json=body, headers=headers), 400, "INVALID_INPUT")


def test_only_owner_can_manage_existing_reservation(client, login, slots):
    slot_id, next_slot, _ = slots
    mine = login(client, "user01")
    other = login(client, "user02")
    reservation = _create(client, mine, slot_id)
    path = f"/api/reservations/{reservation['reservationId']}"
    _error(client.get(path + "/changeable-slots", headers=other), 403, "FORBIDDEN")
    _error(client.put(path, json={"slotId": next_slot}, headers=other), 403, "FORBIDDEN")
    _error(client.post(path + "/cancel", headers=other), 403, "FORBIDDEN")
    _error(client.put("/api/reservations/999999", json={}, headers=other), 404, "NOT_FOUND")


def test_change_slots_cancel_and_sort_reservations(client, login, sql, slots):
    slot_id, next_slot, other_doctor = slots
    headers = login(client, "user01")
    reservation = _create(client, headers, slot_id)
    path = f"/api/reservations/{reservation['reservationId']}"
    options = client.get(path + "/changeable-slots", headers=headers).get_json()
    assert options and next_slot in {slot["slotId"] for slot in options}
    assert options == sorted(options, key=lambda slot: slot["startAt"])
    assert all(set(slot) == {"slotId", "doctorId", "startAt", "endAt", "status"} for slot in options)
    assert all(
        slot["doctorId"] == reservation["doctorId"] and slot["status"] == "AVAILABLE"
        and slot["slotId"] != slot_id
        for slot in options
    )
    _error(client.put(path, json={"slotId": other_doctor}, headers=headers), 409, "SLOT_UNAVAILABLE")
    _error(client.put(path, json={"slotId": slot_id}, headers=headers), 409, "SLOT_UNAVAILABLE")
    _error(client.put(path, json={"slotId": 999999}, headers=headers), 404, "NOT_FOUND")
    response = client.put(path, json={"slotId": next_slot}, headers=headers)
    assert response.status_code == 200 and response.get_json()["slotId"] == next_slot
    assert _availability(client, headers, slot_id).get_json() == {"available": True}
    assert _availability(client, headers, next_slot).get_json() == {"available": False}

    response = client.post(path + "/cancel", headers=headers)
    assert response.status_code == 200 and response.get_json() == {"success": True}
    assert _availability(client, headers, next_slot).get_json() == {"available": True}
    canceled = sql("SELECT canceled_at FROM reservation WHERE reservation_id = %s", (reservation["reservationId"],))
    assert canceled[0]["canceled_at"] is not None
    _error(client.post(path + "/cancel", headers=headers), 400, "INVALID_INPUT")
    _error(client.put(path, json={"slotId": slot_id}, headers=headers), 400, "INVALID_INPUT")

    current = _create(client, headers, slot_id)
    history = client.get("/api/reservations/me", headers=headers).get_json()
    assert [row["reservationId"] for row in history] == [reservation["reservationId"], current["reservationId"]]
    assert [row["status"] for row in history] == ["CANCELED", "CONFIRMED"]


def test_started_reservation_cannot_be_changed_or_canceled(client, login, sql, slots):
    slot_id, next_slot, _ = slots
    headers = login(client, "user01")
    reservation = _create(client, headers, slot_id)
    sql(
        "UPDATE time_slot SET start_at = '2000-01-01 09:00:00', end_at = '2000-01-01 09:30:00' "
        "WHERE slot_id = %s",
        (slot_id,),
    )
    path = f"/api/reservations/{reservation['reservationId']}"
    assert client.get(path + "/changeable-slots", headers=headers).get_json() == []
    _error(client.put(path, json={"slotId": next_slot}, headers=headers), 400, "INVALID_INPUT")
    _error(client.post(path + "/cancel", headers=headers), 400, "INVALID_INPUT")


def _slot_times(start_at, end_at):
    return {"X-Slot-Start-At": start_at, "X-Slot-End-At": end_at}


def test_confirm_checks_that_the_displayed_time_is_still_current(client, login, sql, slots):
    slot_id, _, _ = slots
    auth = login(client, "user01")
    before = _availability(client, auth, slot_id)
    start = before.headers["X-Slot-Start-At"]
    end = before.headers["X-Slot-End-At"]
    _error(_post(client, {**auth, "X-Slot-Start-At": start}, slot_id), 400, "INVALID_INPUT")
    _error(_post(client, {**auth, **_slot_times("invalid", end)}, slot_id), 400, "INVALID_INPUT")

    sql("UPDATE time_slot SET start_at = start_at + INTERVAL 5 MINUTE WHERE slot_id = %s", (slot_id,))
    response = _post(client, {**auth, **_slot_times(start, end)}, slot_id)
    _error(response, 409, "SLOT_UNAVAILABLE")
    assert "변경" in response.get_json()["error"]["message"]
    assert client.get("/api/reservations/me", headers=auth).get_json() == []
    refreshed = _availability(client, auth, slot_id)
    assert refreshed.get_json() == {"available": True}
    refreshed_start = refreshed.headers["X-Slot-Start-At"]
    created = _create(client, {**auth, **_slot_times(refreshed_start, refreshed.headers["X-Slot-End-At"])}, slot_id)
    assert created["startAt"] == refreshed_start != start


def test_change_checks_that_the_selected_time_is_still_current(client, login, sql, slots):
    slot_id, target, _ = slots
    auth = login(client, "user01")
    reservation = _create(client, auth, slot_id)
    path = f"/api/reservations/{reservation['reservationId']}"
    options = client.get(path + "/changeable-slots", headers=auth).get_json()
    selected = next(option for option in options if option["slotId"] == target)

    sql("UPDATE time_slot SET end_at = end_at - INTERVAL 5 MINUTE WHERE slot_id = %s", (target,))
    before = {**auth, **_slot_times(selected["startAt"], selected["endAt"])}
    _error(client.put(path, json={"slotId": target}, headers=before), 409, "SLOT_UNAVAILABLE")
    assert client.get("/api/reservations/me", headers=auth).get_json() == [reservation]
    assert _availability(client, auth, slot_id).get_json() == {"available": False}

    refreshed = _availability(client, auth, target)
    assert refreshed.get_json() == {"available": True}
    refreshed_end = refreshed.headers["X-Slot-End-At"]
    after = {**auth, **_slot_times(refreshed.headers["X-Slot-Start-At"], refreshed_end)}
    response = client.put(path, json={"slotId": target}, headers=after)
    assert response.status_code == 200 and response.get_json()["endAt"] == refreshed_end
    assert _availability(client, auth, slot_id).get_json() == {"available": True}


def test_concurrent_confirm_creates_exactly_one_reservation(app, client, login, sql, slots):
    slot_id, _, _ = slots
    headers = [login(client, user) for user in ("user01", "user02")]
    start = Barrier(len(headers))

    def reserve(auth):
        with app.test_client() as worker:
            start.wait(timeout=10)
            response = _post(worker, auth, slot_id)
            if response.status_code != 201:
                _error(response, 409, "SLOT_UNAVAILABLE")
            return response.status_code

    with ThreadPoolExecutor(max_workers=len(headers)) as workers:
        assert sorted(workers.map(reserve, headers)) == [201, 409]
    result = sql("SELECT COUNT(*) AS n FROM reservation WHERE slot_id = %s AND status = 'CONFIRMED'", (slot_id,))
    assert result == [{"n": 1}]
    assert sql("SELECT status FROM time_slot WHERE slot_id = %s", (slot_id,)) == [{"status": "BOOKED"}]
