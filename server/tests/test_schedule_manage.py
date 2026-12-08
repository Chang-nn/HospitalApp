"""담당: 박세진 ⑤ | 의료진 일정 입력 기능 시험

- 로그인 및 접근 권한 시험
- 일정 조회, 추가, 수정, 삭제 시험
- 날짜 및 시간 입력값 검사
- 시간 중복 및 예약 보호 시험
- 데이터베이스 반영 여부 확인

pytest fixture: client는 API 시험 클라이언트, login은 인증 헤더 생성,
sql은 시험 데이터베이스 조회 및 변경에 사용한다.
매개변수화된 시험은 입력 조건별로 독립적인 사례를 구성한다.
"""

from datetime import date, datetime, time, timedelta

import pytest


BASE_URL = "/api/doctors"


def _url(doctor_id=1):
    """의료진 번호를 받아 일정 관리 API 경로를 반환한다."""
    return f"{BASE_URL}/{doctor_id}/slots"


def _future_day():
    """시험 실행 날짜에 관계없이 미래 날짜를 사용한다."""
    return date.today() + timedelta(days=21)


def _at(hour, minute=0, day=None):
    """공통 계약의 날짜시간 문자열 형식으로 변환한다."""
    return datetime.combine(
        day or _future_day(),
        time(hour, minute),
    ).isoformat(timespec="seconds")


def _create_body(start=None, end=None):
    """시작 및 종료 시간을 포함한 등록 요청 본문을 생성한다."""
    return {
        "action": "CREATE",
        "slot": {
            "startAt": start or _at(9),
            "endAt": end or _at(9, 30),
        },
    }


def _update_body(slot_id, start=None, end=None):
    """일정 번호와 변경 시간을 포함한 수정 요청 본문을 생성한다."""
    return {
        "action": "UPDATE",
        "slot": {
            "slotId": slot_id,
            "startAt": start or _at(10),
            "endAt": end or _at(10, 30),
        },
    }


def _delete_body(slot_id):
    """일정 번호를 포함한 삭제 요청 본문을 생성한다."""
    return {
        "action": "DELETE",
        "slot": {"slotId": slot_id},
    }


def _assert_error(response, status, code):
    """HTTP 상태 코드와 공통 오류 JSON 형식을 확인한다."""
    assert response.status_code == status

    body = response.get_json()

    assert "error" in body
    assert body["error"]["code"] == code
    assert isinstance(body["error"]["message"], str)
    assert body["error"]["message"].strip()


def _assert_success(response):
    """HTTP 200 및 성공 응답 JSON을 검증한다."""
    assert response.status_code == 200
    assert response.get_json() == {"success": True}


def _create_slot(client, login, sql):
    """시험용 진료 일정을 추가하고 일정 번호를 반환한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(),
    )

    _assert_success(response)

    rows = sql(
        """
        SELECT slot_id
        FROM time_slot
        WHERE doctor_id = %s
          AND start_at = %s
        """,
        (1, _at(9)),
    )

    assert len(rows) == 1

    return rows[0]["slot_id"]


def _insert_reservation(sql, slot_id, status):
    """시험용 예약 기록을 생성한다."""
    members = sql(
        "SELECT member_id FROM member WHERE login_id = %s",
        ("user01",),
    )

    member_id = members[0]["member_id"]

    sql(
        """
        INSERT INTO reservation
            (member_id, slot_id, status, canceled_at)
        VALUES (%s, %s, %s, %s)
        """,
        (
            member_id,
            slot_id,
            status,
            datetime.now() if status == "CANCELED" else None,
        ),
    )

    if status == "CONFIRMED":
        sql(
            """
            UPDATE time_slot
            SET status = 'BOOKED'
            WHERE slot_id = %s
            """,
            (slot_id,),
        )


# ==========================================
# 1. 로그인 및 접근 권한 시험
# ==========================================

def test_get_without_token(client):
    """인증 토큰 없는 조회 요청이 401로 거부되는지 확인한다."""
    response = client.get(_url())

    _assert_error(response, 401, "UNAUTHORIZED")


def test_post_without_token(client):
    """인증 토큰 없는 변경 요청이 401로 거부되는지 확인한다."""
    response = client.post(
        _url(),
        json=_create_body(),
    )

    _assert_error(response, 401, "UNAUTHORIZED")


def test_doctor_get_own_slots(client, login):
    """본인 일정 조회, DTO 구조, 날짜 범위 및 시간 정렬을 검증한다."""
    headers = login(client, "doctor01")

    response = client.get(
        _url(1),
        headers=headers,
    )

    assert response.status_code == 200

    rows = response.get_json()

    assert isinstance(rows, list)
    assert len(rows) > 0

    for row in rows:
        assert row["doctorId"] == 1
        assert set(row.keys()) == {
            "slotId",
            "doctorId",
            "startAt",
            "endAt",
            "status",
        }
        assert datetime.fromisoformat(
            row["startAt"]
        ).date() >= date.today()

    starts = [row["startAt"] for row in rows]

    assert starts == sorted(starts)


def test_doctor_get_other_slots(client, login):
    """다른 의료진의 일정 조회가 403으로 차단되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.get(
        _url(2),
        headers=headers,
    )

    _assert_error(response, 403, "FORBIDDEN")


def test_doctor_update_other_slots(client, login, sql):
    """다른 의료진의 일정 수정이 403으로 차단되는지 확인한다."""
    headers = login(client, "doctor01")

    rows = sql(
        """
        SELECT slot_id
        FROM time_slot
        WHERE doctor_id = 2
        ORDER BY start_at
        LIMIT 1
        """
    )

    response = client.post(
        _url(2),
        headers=headers,
        json=_update_body(rows[0]["slot_id"]),
    )

    _assert_error(response, 403, "FORBIDDEN")


def test_user_get_slots_forbidden(client, login):
    """일반 사용자의 일정 관리 조회가 403으로 차단되는지 확인한다."""
    headers = login(client, "user01")

    response = client.get(
        _url(),
        headers=headers,
    )

    _assert_error(response, 403, "FORBIDDEN")


def test_user_create_slot_forbidden(client, login):
    """일반 사용자의 일정 등록이 403으로 차단되는지 확인한다."""
    headers = login(client, "user01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(),
    )

    _assert_error(response, 403, "FORBIDDEN")


def test_admin_get_slots(client, login):
    """관리자가 지정된 의료진의 일정을 조회할 수 있는지 확인한다."""
    headers = login(client, "admin01")

    response = client.get(
        _url(2),
        headers=headers,
    )

    assert response.status_code == 200

    assert all(
        row["doctorId"] == 2
        for row in response.get_json()
    )


def test_admin_create_slot(client, login):
    """관리자가 지정된 의료진의 일정을 등록할 수 있는지 확인한다."""
    headers = login(client, "admin01")

    response = client.post(
        _url(2),
        headers=headers,
        json=_create_body(),
    )

    _assert_success(response)


# ==========================================
# 2. 존재하지 않는 의료진 및 일정 시험
# ==========================================

def test_get_doctor_not_found(client, login):
    """존재하지 않는 의료진 조회가 404로 응답하는지 확인한다."""
    headers = login(client, "admin01")

    response = client.get(
        _url(999999),
        headers=headers,
    )

    _assert_error(response, 404, "NOT_FOUND")


def test_post_doctor_not_found(client, login):
    """존재하지 않는 의료진 일정 변경이 404로 응답하는지 확인한다."""
    headers = login(client, "admin01")

    response = client.post(
        _url(999999),
        headers=headers,
        json=_create_body(),
    )

    _assert_error(response, 404, "NOT_FOUND")


def test_update_other_doctor_slot_id(client, login, sql):
    """본인 경로로 다른 의료진의 일정을 수정하면 404인지 확인한다."""
    headers = login(client, "doctor01")

    rows = sql(
        """
        SELECT slot_id
        FROM time_slot
        WHERE doctor_id = 2
        LIMIT 1
        """
    )

    response = client.post(
        _url(1),
        headers=headers,
        json=_update_body(rows[0]["slot_id"]),
    )

    _assert_error(response, 404, "NOT_FOUND")


def test_update_slot_not_found(client, login):
    """존재하지 않는 일정 수정이 404인지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_update_body(999999),
    )

    _assert_error(response, 404, "NOT_FOUND")


def test_delete_slot_not_found(client, login):
    """존재하지 않는 일정 삭제가 404인지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_delete_body(999999),
    )

    _assert_error(response, 404, "NOT_FOUND")


# ==========================================
# 3. 날짜 및 시간 입력값 시험
# ==========================================

@pytest.mark.parametrize(
    "start_hour,end_hour",
    [
        (10, 9),
        (9, 9),
    ],
)
def test_invalid_time_order(
    client, login, start_hour, end_hour
):
    """시간 역전 및 동일 시간이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(start_hour),
            _at(end_hour),
        ),
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_different_dates(client, login):
    """시작일과 종료일이 다르면 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(23),
            _at(
                1,
                day=_future_day() + timedelta(days=1),
            ),
        ),
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_duration_over_four_hours(client, login):
    """4시간 1분 일정이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(9),
            _at(13, 1),
        ),
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_duration_exactly_four_hours(client, login):
    """정확히 4시간인 일정 등록이 허용되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(9),
            _at(13),
        ),
    )

    _assert_success(response)


def test_past_schedule(client, login):
    """과거 일정 등록이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    yesterday = date.today() - timedelta(days=1)

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(9, day=yesterday),
            _at(9, 30, day=yesterday),
        ),
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_invalid_datetime_format(client, login):
    """잘못된 날짜시간 문자열이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            "invalid-date",
            _at(10),
        ),
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_invalid_action(client, login):
    """정의되지 않은 작업이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    body = _create_body()
    body["action"] = "INVALID"

    response = client.post(
        _url(),
        headers=headers,
        json=body,
    )

    _assert_error(response, 400, "INVALID_INPUT")


@pytest.mark.parametrize(
    "action,missing_field",
    [
        ("CREATE", "startAt"),
        ("CREATE", "endAt"),
        ("UPDATE", "slotId"),
        ("UPDATE", "startAt"),
        ("UPDATE", "endAt"),
        ("DELETE", "slotId"),
    ],
)
def test_missing_required_field(
    client, login, action, missing_field
):
    """작업별 필수 항목 누락이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    body = {
        "action": action,
        "slot": {
            "slotId": 1,
            "startAt": _at(9),
            "endAt": _at(9, 30),
        },
    }

    body["slot"].pop(missing_field)

    response = client.post(
        _url(),
        headers=headers,
        json=body,
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_missing_action(client, login):
    """작업 종류 누락이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    body = _create_body()
    body.pop("action")

    response = client.post(
        _url(),
        headers=headers,
        json=body,
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_missing_slot(client, login):
    """일정 객체 누락이 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json={"action": "CREATE"},
    )

    _assert_error(response, 400, "INVALID_INPUT")


def test_invalid_slot_type(client, login):
    """일정 객체가 배열이면 400으로 거부되는지 확인한다."""
    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json={
            "action": "CREATE",
            "slot": [],
        },
    )

    _assert_error(response, 400, "INVALID_INPUT")


# ==========================================
# 4. 일정 추가 및 DB 반영 시험
# ==========================================

def test_create_slot_saved_to_db(client, login, sql):
    """등록된 일정의 의료진 번호, 시간 및 AVAILABLE 상태를 DB에서 검증한다."""
    slot_id = _create_slot(client, login, sql)

    rows = sql(
        "SELECT * FROM time_slot WHERE slot_id = %s",
        (slot_id,),
    )

    assert len(rows) == 1

    row = rows[0]

    assert row["doctor_id"] == 1
    assert row["status"] == "AVAILABLE"

    assert row["start_at"].isoformat() == _at(9)
    assert row["end_at"].isoformat() == _at(9, 30)


# ==========================================
# 5. 시간 중복 검사 시험
# ==========================================

def test_create_overlapping_slot(client, login, sql):
    """부분적으로 겹치는 일정 등록이 409로 차단되는지 확인한다."""
    _create_slot(client, login, sql)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(9, 15),
            _at(9, 45),
        ),
    )

    _assert_error(
        response, 409, "SCHEDULE_CONFLICT"
    )


def test_create_same_time_slot(client, login, sql):
    """동일한 시간의 일정 등록이 409로 차단되는지 확인한다."""
    _create_slot(client, login, sql)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(),
    )

    _assert_error(
        response, 409, "SCHEDULE_CONFLICT"
    )


@pytest.mark.parametrize(
    "start_hour,start_minute,end_hour,end_minute",
    [
        (8, 30, 9, 0),
        (9, 30, 10, 0),
    ],
)
def test_adjacent_slots_allowed(
    client,
    login,
    sql,
    start_hour,
    start_minute,
    end_hour,
    end_minute,
):
    """앞뒤 일정의 경계 시간이 일치하는 경우 등록이 허용되는지 확인한다."""
    _create_slot(client, login, sql)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(start_hour, start_minute),
            _at(end_hour, end_minute),
        ),
    )

    _assert_success(response)


def test_update_excludes_own_slot(client, login, sql):
    """수정 대상 자체를 중복 검사에서 제외하고 DB에 변경 시간이 반영되는지 확인한다."""
    slot_id = _create_slot(client, login, sql)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_update_body(
            slot_id,
            _at(9, 10),
            _at(9, 40),
        ),
    )

    _assert_success(response)

    rows = sql(
        """
        SELECT start_at, end_at
        FROM time_slot
        WHERE slot_id = %s
        """,
        (slot_id,),
    )

    assert rows[0]["start_at"].isoformat() == _at(9, 10)
    assert rows[0]["end_at"].isoformat() == _at(9, 40)


def test_update_overlapping_other_slot(
    client, login, sql
):
    """다른 일정과 겹치는 수정 요청이 409로 차단되는지 확인한다."""
    slot_id = _create_slot(client, login, sql)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_create_body(
            _at(10),
            _at(10, 30),
        ),
    )

    _assert_success(response)

    response = client.post(
        _url(),
        headers=headers,
        json=_update_body(
            slot_id,
            _at(10, 15),
            _at(10, 45),
        ),
    )

    _assert_error(
        response, 409, "SCHEDULE_CONFLICT"
    )


def test_different_doctor_same_time(
    client, login, sql
):
    """서로 다른 의료진의 동일 시간 일정 등록이 허용되는지 확인한다."""
    _create_slot(client, login, sql)

    headers = login(client, "doctor02")

    response = client.post(
        _url(2),
        headers=headers,
        json=_create_body(),
    )

    _assert_success(response)


# ==========================================
# 6. 예약 보호 시험
# ==========================================

@pytest.mark.parametrize(
    "status",
    ["CONFIRMED", "CANCELED"],
)
def test_reserved_slot_update_forbidden(
    client, login, sql, status
):
    """확정 및 취소 예약 기록이 있는 일정의 수정 차단과 기존 시간 유지를 검증한다."""
    slot_id = _create_slot(client, login, sql)

    _insert_reservation(sql, slot_id, status)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_update_body(slot_id),
    )

    _assert_error(
        response, 409, "SCHEDULE_CONFLICT"
    )

    rows = sql(
        "SELECT start_at FROM time_slot WHERE slot_id = %s",
        (slot_id,),
    )

    assert rows[0]["start_at"].isoformat() == _at(9)


@pytest.mark.parametrize(
    "status",
    ["CONFIRMED", "CANCELED"],
)
def test_reserved_slot_delete_forbidden(
    client, login, sql, status
):
    """확정 및 취소 예약 기록이 있는 일정의 삭제 차단과 DB 행 유지를 검증한다."""
    slot_id = _create_slot(client, login, sql)

    _insert_reservation(sql, slot_id, status)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_delete_body(slot_id),
    )

    _assert_error(
        response, 409, "SCHEDULE_CONFLICT"
    )

    rows = sql(
        "SELECT slot_id FROM time_slot WHERE slot_id = %s",
        (slot_id,),
    )

    assert len(rows) == 1


def test_booked_slot_without_history_protected(
    client, login, sql
):
    """예약 기록이 없어도 BOOKED 상태이면 수정 및 삭제가 차단되는지 확인한다."""
    slot_id = _create_slot(client, login, sql)

    sql(
        """
        UPDATE time_slot
        SET status = 'BOOKED'
        WHERE slot_id = %s
        """,
        (slot_id,),
    )

    headers = login(client, "doctor01")

    for body in (
        _update_body(slot_id),
        _delete_body(slot_id),
    ):
        response = client.post(
            _url(),
            headers=headers,
            json=body,
        )

        _assert_error(
            response, 409, "SCHEDULE_CONFLICT"
        )


# ==========================================
# 7. 정상 삭제 및 DB 반영 시험
# ==========================================

def test_delete_unreserved_slot(client, login, sql):
    """예약 기록이 없는 일정의 정상 삭제와 DB 행 제거를 검증한다."""
    slot_id = _create_slot(client, login, sql)

    headers = login(client, "doctor01")

    response = client.post(
        _url(),
        headers=headers,
        json=_delete_body(slot_id),
    )

    _assert_success(response)

    rows = sql(
        "SELECT slot_id FROM time_slot WHERE slot_id = %s",
        (slot_id,),
    )

    assert rows == []