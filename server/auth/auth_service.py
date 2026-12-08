"""담당: 고영창 (공통) | 인증·권한 (공통 계약 12장)

회원 ID는 토큰에서만 얻는다. 요청 본문·주소의 회원 ID는 믿지 않는다.
    member_id = AuthService.current_member_id()     # 토큰 없음·만료·탈퇴 회원이면 401
"""
from flask import Flask, g
from flask_jwt_extended import (JWTManager, create_access_token, get_jwt_identity,
                                verify_jwt_in_request)

from db import transaction
from domain.enums import AccountStatus, MemberRole
from errors import ApiError, error_response

_UNAUTHORIZED = ("UNAUTHORIZED", "로그인이 필요합니다.", 401)


class AuthService:
    """토큰 발급과 현재 회원·역할·권한 확인. 회원 정보는 항상 토큰과 DB에서만 얻는다."""
    @staticmethod
    def issue_token(member_id: int, role: MemberRole | str) -> str:
        """회원 번호를 identity로, 역할을 role 클레임으로 담은 JWT를 발급한다."""
        role_value = role.value if isinstance(role, MemberRole) else str(role)
        return create_access_token(identity=str(member_id), additional_claims={"role": role_value})

    @staticmethod
    def current_member_id() -> int:
        """현재 요청의 회원 번호. 토큰이 없거나 만료·탈퇴 회원이면 401."""
        return AuthService._current_member()["member_id"]

    @staticmethod
    def current_role() -> MemberRole:
        """현재 요청 회원의 역할 (USER·DOCTOR·ADMIN)."""
        return MemberRole(AuthService._current_member()["role"])

    @staticmethod
    def current_doctor_id() -> int:
        """의료진 계정이면 연결된 doctor_id, 아니면 403."""
        member = AuthService._current_member()
        if member["role"] == MemberRole.DOCTOR.value and member["doctor_id"] is not None:
            return member["doctor_id"]
        raise ApiError("FORBIDDEN", "의료진만 사용할 수 있습니다.", 403)

    @staticmethod
    def check_permission(doctor_id: int) -> bool:
        """ADMIN이면 True, DOCTOR면 본인 doctor_id일 때 True, 그 밖은 False."""
        member = AuthService._current_member()
        if member["role"] == MemberRole.ADMIN.value:
            return True
        if member["role"] == MemberRole.DOCTOR.value:
            return member["doctor_id"] is not None and member["doctor_id"] == doctor_id
        return False

    # ---- 내부 함수 ----
    @staticmethod
    def _current_member() -> dict:
        """토큰 확인 + DB에서 회원 상태 확인 (요청 하나에 한 번만 조회)."""
        if "auth_member" in g:
            return g.auth_member
        verify_jwt_in_request()
        try:
            member_id = int(get_jwt_identity())
        except (TypeError, ValueError):
            raise ApiError(*_UNAUTHORIZED)
        with transaction() as cur:
            cur.execute(
                "SELECT m.member_id, m.role, m.account_status, d.doctor_id "
                "FROM member m LEFT JOIN doctor d ON d.member_id = m.member_id "
                "WHERE m.member_id = %s",
                (member_id,),
            )
            row = cur.fetchone()
        if row is None or row["account_status"] != AccountStatus.ACTIVE.value:
            raise ApiError(*_UNAUTHORIZED)
        g.auth_member = row
        return row


def init_auth(app: Flask) -> JWTManager:
    """JWT 설정과 토큰 오류 응답(401)을 등록한다."""
    jwt = JWTManager(app)

    @jwt.unauthorized_loader
    def _missing(reason):
        """토큰 없음 → 401."""
        return error_response(*_UNAUTHORIZED)

    @jwt.invalid_token_loader
    def _invalid(reason):
        """형식이 틀린 토큰 → 401."""
        return error_response(*_UNAUTHORIZED)

    @jwt.expired_token_loader
    def _expired(header, payload):
        """만료된 토큰 → 401 (다시 로그인 안내)."""
        return error_response("UNAUTHORIZED", "로그인이 만료되었습니다. 다시 로그인하세요.", 401)

    return jwt
