"""담당: 고영창 ① | 회원 관리 시험 (공통 계약 9장 ①, 14장)"""
import pytest

from auth.auth_service import AuthService

PASSWORD = "Mnu-test-2026"  # docs/시험계정.md


def _error(resp, status, code):
    assert resp.status_code == status, resp.get_data(as_text=True)
    assert resp.get_json()["error"]["code"] == code


def _login(client, login_id, password=PASSWORD):
    return client.post("/api/auth/login", json={"loginId": login_id, "password": password})


# ---------- 가입 ----------
def test_sign_up_then_login(client, sql):
    resp = client.post("/api/members", json={"loginId": "new_user1", "password": "abcd1234"})
    assert resp.status_code == 201 and resp.get_json() == {"success": True}

    row = sql("SELECT role, account_status, password_hash FROM member WHERE login_id = 'new_user1'")[0]
    assert row["role"] == "USER" and row["account_status"] == "ACTIVE"
    assert row["password_hash"] != "abcd1234" and row["password_hash"].startswith("$2")  # bcrypt 해시

    body = _login(client, "new_user1", "abcd1234").get_json()
    assert body["role"] == "USER" and body["doctorId"] is None and body["token"]


def test_sign_up_duplicate_login_id(client):
    _error(client.post("/api/members", json={"loginId": "user01", "password": "abcd1234"}), 409, "DUPLICATE_LOGIN_ID")


@pytest.mark.parametrize("login_id,password", [
    ("abc", "abcd1234"),            # 아이디 3자
    ("a" * 21, "abcd1234"),         # 아이디 21자
    ("user-01", "abcd1234"),        # 허용하지 않는 문자
    ("사용자01", "abcd1234"),        # 한글
    ("good_id", "short7c"),         # 비밀번호 7자
    ("good_id", "x" * 65),          # 비밀번호 65자
    (None, "abcd1234"),
    ("good_id", None),
    (1234, "abcd1234"),             # 문자열 아님
])
def test_sign_up_invalid_input(client, sql, login_id, password):
    _error(client.post("/api/members", json={"loginId": login_id, "password": password}), 400, "INVALID_INPUT")
    assert sql("SELECT COUNT(*) AS n FROM member")[0]["n"] == 6


def test_sign_up_boundaries_ok(client):
    assert client.post("/api/members", json={"loginId": "a_b1", "password": "x" * 8}).status_code == 201
    assert client.post("/api/members", json={"loginId": "z" * 20, "password": "y" * 64}).status_code == 201


def test_sign_up_without_json_body(client):
    _error(client.post("/api/members", data="x", content_type="text/plain"), 400, "INVALID_INPUT")


# ---------- 로그인 ----------
def test_login_user(client, app):
    resp = _login(client, "user01")
    assert resp.status_code == 200
    body = resp.get_json()
    assert set(body) == {"memberId", "role", "doctorId", "token"}
    assert body["memberId"] == 1 and body["role"] == "USER" and body["doctorId"] is None
    # 발급된 토큰으로 회원 확인이 된다
    with app.test_request_context(headers={"Authorization": f"Bearer {body['token']}"}):
        assert AuthService.current_member_id() == 1


def test_login_doctor_has_doctor_id(client):
    body = _login(client, "doctor02").get_json()
    assert body["role"] == "DOCTOR" and body["doctorId"] == 2


def test_login_admin(client):
    body = _login(client, "admin01").get_json()
    assert body["role"] == "ADMIN" and body["doctorId"] is None


def test_login_wrong_password_and_unknown_id_same_error(client):
    wrong = _login(client, "user01", "wrong-password")
    unknown = _login(client, "no_such_user", PASSWORD)
    _error(wrong, 401, "UNAUTHORIZED")
    _error(unknown, 401, "UNAUTHORIZED")
    assert wrong.get_json() == unknown.get_json()  # 아이디 존재 여부를 알려 주지 않는다


def test_login_withdrawn_account(client):
    _error(_login(client, "withdrawn01"), 409, "ACCOUNT_NOT_ACTIVE")


def test_login_withdrawn_account_wrong_password_is_401(client):
    _error(_login(client, "withdrawn01", "wrong-password"), 401, "UNAUTHORIZED")


@pytest.mark.parametrize("body", [{}, {"loginId": "user01"}, {"password": PASSWORD}, {"loginId": "", "password": ""}])
def test_login_missing_fields(client, body):
    _error(client.post("/api/auth/login", json=body), 400, "INVALID_INPUT")


# ---------- 탈퇴 ----------
def test_withdraw_needs_token(client):
    _error(client.post("/api/members/me/withdraw", json={"confirmPassword": PASSWORD}), 401, "UNAUTHORIZED")


def test_withdraw_wrong_password(client, login, sql):
    resp = client.post("/api/members/me/withdraw", json={"confirmPassword": "wrong-password"}, headers=login(client, "user01"))
    _error(resp, 401, "UNAUTHORIZED")
    assert sql("SELECT account_status FROM member WHERE login_id = 'user01'")[0]["account_status"] == "ACTIVE"


def test_withdraw_missing_password(client, login):
    _error(client.post("/api/members/me/withdraw", json={}, headers=login(client, "user01")), 400, "INVALID_INPUT")


def test_withdraw_cancels_confirmed_reservations(client, login, sql):
    """알고리즘 시험: 탈퇴하면 한 번에 확정 예약 취소 + 시간대 AVAILABLE, 다른 회원 예약은 그대로."""
    sql("INSERT INTO reservation (member_id, slot_id, status) VALUES (1, 1, 'CONFIRMED'), (1, 2, 'CONFIRMED'), (2, 3, 'CONFIRMED')")
    sql("INSERT INTO reservation (member_id, slot_id, status, canceled_at) VALUES (1, 4, 'CANCELED', NOW())")
    sql("UPDATE time_slot SET status = 'BOOKED' WHERE slot_id IN (1, 2, 3)")
    headers = login(client, "user01")

    resp = client.post("/api/members/me/withdraw", json={"confirmPassword": PASSWORD}, headers=headers)
    assert resp.status_code == 200 and resp.get_json() == {"success": True}

    assert sql("SELECT account_status FROM member WHERE member_id = 1")[0]["account_status"] == "WITHDRAWN"
    mine = sql("SELECT status, canceled_at FROM reservation WHERE member_id = 1")
    assert all(r["status"] == "CANCELED" and r["canceled_at"] is not None for r in mine)
    slots = {r["slot_id"]: r["status"] for r in sql("SELECT slot_id, status FROM time_slot WHERE slot_id IN (1, 2, 3)")}
    assert slots == {1: "AVAILABLE", 2: "AVAILABLE", 3: "BOOKED"}
    assert sql("SELECT status FROM reservation WHERE member_id = 2")[0]["status"] == "CONFIRMED"

    # 기존 토큰은 더 이상 쓸 수 없고, 다시 로그인하면 409
    _error(client.post("/api/members/me/withdraw", json={"confirmPassword": PASSWORD}, headers=headers), 401, "UNAUTHORIZED")
    _error(_login(client, "user01"), 409, "ACCOUNT_NOT_ACTIVE")


def test_withdrawn_login_id_cannot_be_reused(client):
    _error(client.post("/api/members", json={"loginId": "withdrawn01", "password": "abcd1234"}), 409, "DUPLICATE_LOGIN_ID")
