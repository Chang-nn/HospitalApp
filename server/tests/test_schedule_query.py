"""담당: 최비아 ③ | 의료진 일정 조회 시험."""
from datetime import date, datetime, time, timedelta

import pytest


def _assert_error(response, status, code):
    assert response.status_code == status
    error = response.get_json()["error"]
    assert error["code"] == code
    assert error["message"]


@pytest.mark.nodb
@pytest.mark.parametrize("path", [
    "/departments",
    "/departments/1/doctors",
    "/doctors/1/available-dates",
    "/doctors/1/available-slots?date=2026-12-10",
    "/doctors/me/slots",
])
def test_schedule_requires_token(client, path):
    _assert_error(client.get("/api" + path), 401, "UNAUTHORIZED")


def test_departments_and_doctors(client, login):
    headers = login(client, "user01")
    response = client.get("/api/departments", headers=headers)
    assert response.status_code == 200
    departments = response.get_json()
    assert len(departments) == 5
    for department in departments:
        department_id = department["departmentId"]
        response = client.get(f"/api/departments/{department_id}/doctors", headers=headers)
        assert response.status_code == 200
        doctors = response.get_json()
        assert len(doctors) == 2
        assert all(doctor["departmentId"] == department_id for doctor in doctors)
        assert all(doctor["departmentName"] == department["name"] for doctor in doctors)
        assert [doctor["name"] for doctor in doctors] == sorted(doctor["name"] for doctor in doctors)


def test_schedule_rejects_unknown_ids_and_invalid_dates(client, login):
    headers = login(client, "user01")
    for path in (
        "/departments/999999/doctors",
        "/doctors/999999/available-dates",
        "/doctors/999999/available-slots?date=2026-12-10",
    ):
        _assert_error(client.get("/api" + path, headers=headers), 404, "NOT_FOUND")

    for query in ("", "?date=2026-13-40", "?date=20261210", "?date=2026-W50-4"):
        response = client.get("/api/doctors/1/available-slots" + query, headers=headers)
        _assert_error(response, 400, "INVALID_INPUT")


def test_availability_filters_and_sorts_slots_and_dates(client, login, sql):
    headers = login(client, "user01")
    first_day = date.today() + timedelta(days=20)
    second_day = first_day + timedelta(days=1)
    past = datetime.combine(date.today() - timedelta(days=1), time(9))
    early = datetime.combine(first_day, time(9))
    booked = datetime.combine(first_day, time(10))
    late = datetime.combine(first_day, time(11))
    later_day = datetime.combine(second_day, time(9))
    sql("DELETE FROM time_slot WHERE doctor_id = %s", (1,))
    for start in (later_day, late, past, booked, early):
        sql(
            "INSERT INTO time_slot (doctor_id, start_at, end_at, status) VALUES (%s, %s, %s, 'AVAILABLE')",
            (1, start, start + timedelta(minutes=30)),
        )
    sql("UPDATE time_slot SET status = 'BOOKED' WHERE doctor_id = %s AND start_at = %s", (1, booked))

    base = "/api/doctors/1"
    response = client.get(f"{base}/available-slots?date={first_day}", headers=headers)
    assert response.status_code == 200
    slots = response.get_json()
    assert [slot["startAt"] for slot in slots] == [early.isoformat(), late.isoformat()]
    assert all(slot["doctorId"] == 1 and slot["status"] == "AVAILABLE" for slot in slots)
    assert set(slots[0]) == {"slotId", "doctorId", "startAt", "endAt", "status"}
    assert client.get(f"{base}/available-slots?date={past.date()}", headers=headers).get_json() == []

    # includeBooked=true: 예약된 시간도 BOOKED 로 함께, 지난 시간은 여전히 빠진다
    response = client.get(f"{base}/available-slots?date={first_day}&includeBooked=true", headers=headers)
    assert response.status_code == 200
    assert [(slot["startAt"], slot["status"]) for slot in response.get_json()] == [
        (early.isoformat(), "AVAILABLE"),
        (booked.isoformat(), "BOOKED"),
        (late.isoformat(), "AVAILABLE"),
    ]

    response = client.get(base + "/available-dates", headers=headers)
    assert response.status_code == 200
    assert response.get_json() == [first_day.isoformat(), second_day.isoformat()]
    # withCount=true: 날짜마다 남은(AVAILABLE) 시간대 수 — 첫날은 09:00·11:00 두 개 (10:00 은 BOOKED)
    response = client.get(base + "/available-dates?withCount=true", headers=headers)
    assert response.get_json() == [
        {"date": first_day.isoformat(), "availableCount": 2},
        {"date": second_day.isoformat(), "availableCount": 1},
    ]
    sql(
        "UPDATE time_slot SET status = 'BOOKED' WHERE doctor_id = %s AND DATE(start_at) = %s",
        (1, first_day),
    )
    assert client.get(base + "/available-dates", headers=headers).get_json() == [second_day.isoformat()]


def test_my_slots_are_scoped_to_the_current_doctor(client, login, sql):
    path = "/api/doctors/me/slots"
    _assert_error(client.get(path, headers=login(client, "user01")), 403, "FORBIDDEN")

    doctor_id = sql(
        "SELECT d.doctor_id FROM doctor d JOIN member m ON m.member_id = d.member_id WHERE m.login_id = %s",
        ("doctor01",),
    )[0]["doctor_id"]
    today = datetime.combine(date.today(), time.min)
    for start in (today - timedelta(days=1), today):
        sql(
            "INSERT INTO time_slot (doctor_id, start_at, end_at, status) VALUES (%s, %s, %s, 'BOOKED')",
            (doctor_id, start, start + timedelta(minutes=30)),
        )
    response = client.get(path, headers=login(client, "doctor01"))
    assert response.status_code == 200
    slots = response.get_json()
    assert slots[0]["startAt"] == today.isoformat()
    assert slots[0]["status"] == "BOOKED"
    assert all(slot["doctorId"] == doctor_id for slot in slots)
    assert [slot["startAt"] for slot in slots] == sorted(slot["startAt"] for slot in slots)


def test_withdrawn_member_cannot_view_schedule(client, login, sql):
    headers = login(client, "user01")
    sql("UPDATE member SET account_status = 'WITHDRAWN' WHERE login_id = %s", ("user01",))
    _assert_error(client.get("/api/departments", headers=headers), 401, "UNAUTHORIZED")
