"""담당: 고영창 (공통) | 공통 기반 시험 — 라우트 등록, 오류 형식, 인증·권한, 시험 데이터"""
import pytest
from flask_jwt_extended import create_access_token

from auth.auth_service import AuthService
from dao.common_dao import CommonDao
from errors import ApiError

# 공통 계약 9장의 API 17개 (메서드, 경로, 토큰 필요)
ROUTES = [
    ("POST", "/api/members", False),
    ("POST", "/api/auth/login", False),
    ("POST", "/api/members/me/withdraw", True),
    ("POST", "/api/symptoms/analyze", True),
    ("GET", "/api/departments", True),
    ("GET", "/api/departments/1/doctors", True),
    ("GET", "/api/doctors/1/available-dates", True),
    ("GET", "/api/doctors/1/available-slots", True),
    ("GET", "/api/doctors/me/slots", True),
    ("GET", "/api/slots/1/availability", True),
    ("POST", "/api/reservations", True),
    ("GET", "/api/reservations/me", True),
    ("GET", "/api/reservations/1/changeable-slots", True),
    ("PUT", "/api/reservations/1", True),
    ("POST", "/api/reservations/1/cancel", True),
    ("GET", "/api/doctors/1/slots", True),
    ("POST", "/api/doctors/1/slots", True),
]


def _assert_error(resp, status: int, code: str):
    assert resp.status_code == status, resp.get_data(as_text=True)
    body = resp.get_json()
    assert set(body) == {"error"}
    assert body["error"]["code"] == code
    assert isinstance(body["error"]["message"], str) and body["error"]["message"]


# ---------- DB 없이 ----------
@pytest.mark.nodb
def test_all_17_routes_registered(app):
    assert len(ROUTES) == 17
    adapter = app.url_map.bind("localhost")
    for method, path, _ in ROUTES:
        adapter.match(path, method=method)  # 없으면 NotFound / MethodNotAllowed


@pytest.mark.nodb
def test_me_slots_and_doctor_slots_do_not_mix(app):
    adapter = app.url_map.bind("localhost")
    assert adapter.match("/api/doctors/me/slots", method="GET")[0] == "schedule_query._route_get_my_slots"
    assert adapter.match("/api/doctors/1/slots", method="GET")[0] == "schedule_manage._route_get_existing_slots"


@pytest.mark.nodb
@pytest.mark.parametrize("method,path", [(m, p) for m, p, auth in ROUTES if auth])
def test_protected_routes_need_token(client, method, path):
    _assert_error(client.open(path, method=method, json={}), 401, "UNAUTHORIZED")


@pytest.mark.nodb
def test_broken_token_is_401(client):
    resp = client.get("/api/departments", headers={"Authorization": "Bearer not-a-token"})
    _assert_error(resp, 401, "UNAUTHORIZED")


@pytest.mark.nodb
def test_unknown_path_is_404_json(client):
    _assert_error(client.get("/api/no-such-path"), 404, "NOT_FOUND")


@pytest.mark.nodb
def test_non_json_body_is_400(client):
    resp = client.post("/api/auth/login", data="loginId=user01", content_type="text/plain")
    _assert_error(resp, 400, "INVALID_INPUT")


# ---------- 시험 데이터 ----------
def test_seed_data(sql):
    assert sql("SELECT COUNT(*) AS n FROM department")[0]["n"] == 5
    assert sql("SELECT COUNT(*) AS n FROM doctor")[0]["n"] == 10
    roles = {r["login_id"]: (r["role"], r["account_status"]) for r in sql("SELECT * FROM member")}
    assert roles["user01"] == ("USER", "ACTIVE")
    assert roles["doctor01"] == ("DOCTOR", "ACTIVE")
    assert roles["admin01"] == ("ADMIN", "ACTIVE")
    assert roles["withdrawn01"] == ("USER", "WITHDRAWN")
    slots = sql("SELECT COUNT(*) AS n, MIN(TIME(start_at)) AS first, MAX(TIME(end_at)) AS last FROM time_slot")[0]
    assert slots["n"] > 0
    assert str(slots["first"]) == "9:00:00" and str(slots["last"]) == "12:00:00"
    assert sql("SELECT COUNT(*) AS n FROM time_slot WHERE status <> 'AVAILABLE'")[0]["n"] == 0
    assert sql("SELECT COUNT(*) AS n FROM time_slot WHERE WEEKDAY(start_at) >= 5")[0]["n"] == 0


def test_one_confirmed_reservation_per_slot_in_db(sql):
    import pymysql
    sql("INSERT INTO reservation (member_id, slot_id, status) VALUES (1, 1, 'CONFIRMED')")
    with pytest.raises(pymysql.err.IntegrityError):
        sql("INSERT INTO reservation (member_id, slot_id, status) VALUES (2, 1, 'CONFIRMED')")
    # 취소된 예약은 여러 건 있어도 된다
    sql("UPDATE reservation SET status = 'CANCELED' WHERE slot_id = 1")
    sql("INSERT INTO reservation (member_id, slot_id, status) VALUES (2, 1, 'CONFIRMED')")


# ---------- 공통 조회 ----------
def test_common_dao():
    assert [d.name for d in CommonDao.find_all_departments()][:2] == ["내과", "이비인후과"]
    assert CommonDao.find_department(999) is None
    doctor = CommonDao.find_doctor(1)
    assert doctor.department_name == "내과" and doctor.member_id is not None
    slot = CommonDao.find_slot(1)
    assert slot.doctor_name and slot.department_name and slot.status == "AVAILABLE"
    assert CommonDao.find_slot(999999) is None


# ---------- 인증·권한 ----------
def _in_request(app, headers, fn):
    with app.test_request_context(headers=headers):
        return fn()


def test_auth_current_member(app, login):
    h = login(None, "user01")
    assert _in_request(app, h, AuthService.current_member_id) == 1
    assert _in_request(app, h, AuthService.current_role).value == "USER"


def test_auth_withdrawn_member_is_401(app, login):
    h = login(None, "withdrawn01")
    with pytest.raises(ApiError) as e:
        _in_request(app, h, AuthService.current_member_id)
    assert e.value.status == 401


def test_auth_unknown_member_is_401(app):
    with app.app_context():
        token = create_access_token(identity="999", additional_claims={"role": "USER"})
    with pytest.raises(ApiError) as e:
        _in_request(app, {"Authorization": f"Bearer {token}"}, AuthService.current_member_id)
    assert e.value.status == 401


def test_auth_doctor_id_and_permission(app, login):
    doctor = login(None, "doctor01")
    assert _in_request(app, doctor, AuthService.current_doctor_id) == 1
    assert _in_request(app, doctor, lambda: AuthService.check_permission(1)) is True
    assert _in_request(app, doctor, lambda: AuthService.check_permission(2)) is False

    admin = login(None, "admin01")
    assert _in_request(app, admin, lambda: AuthService.check_permission(2)) is True

    user = login(None, "user01")
    assert _in_request(app, user, lambda: AuthService.check_permission(1)) is False
    with pytest.raises(ApiError) as e:
        _in_request(app, user, AuthService.current_doctor_id)
    assert e.value.status == 403
