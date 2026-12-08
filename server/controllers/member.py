"""담당: 고영창 ① | 회원 관리 — MemberController (공통 계약 9장 ①)

- 가입: 아이디 영문·숫자·_ 4~20자, 비밀번호 8~64자. 비밀번호는 bcrypt 해시로만 저장
- 로그인: 비밀번호 확인 → 탈퇴 계정이면 409 → JWT 발급 (의료진이면 doctorId 포함)
- 탈퇴: 비밀번호 재확인 → 한 트랜잭션으로 회원 탈퇴 + 확정 예약 취소. 이후 그 회원의 토큰은 401
"""
import re

import pymysql
from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from auth.auth_service import AuthService
from dao.member_dao import MemberDao
from domain.entities import Member
from domain.enums import AccountStatus, MemberRole
from dto.common import success
from dto.member import login_result_dto
from errors import ApiError, json_body

bp = Blueprint("member", __name__)

_LOGIN_ID = re.compile(r"[A-Za-z0-9_]{4,20}")
_PASSWORD_MIN, _PASSWORD_MAX = 8, 64
# 없는 아이디로 로그인할 때도 비밀번호 확인과 비슷한 시간이 걸리게 하는 해시 (아이디 존재 여부 추측 방지)
_DUMMY_MEMBER = Member.create("dummy_user", "dummy-password-0000")

_LOGIN_FAILED = ("UNAUTHORIZED", "아이디 또는 비밀번호가 올바르지 않습니다.", 401)


class MemberController:
    """회원 가입·로그인·탈퇴 요청을 처리한다 (클래스 다이어그램 MemberController)."""
    @staticmethod
    def sign_up(login_id, password) -> None:
        """아이디·비밀번호 규칙을 확인하고 새 회원을 저장한다. 아이디가 이미 있으면 409 DUPLICATE_LOGIN_ID."""
        MemberController._validate_login_id(login_id)
        MemberController._validate_password(password)
        if MemberDao.find_by_login_id(login_id) is not None:
            raise MemberController._duplicate()
        try:
            MemberDao.insert(Member.create(login_id, password))
        except pymysql.err.IntegrityError:
            # 동시에 같은 아이디로 가입한 경우 (DB UNIQUE 가 막음)
            raise MemberController._duplicate()

    @staticmethod
    def login(login_id, password) -> dict:
        """아이디·비밀번호를 확인하고 토큰을 발급한다.

        없는 아이디도 비밀번호 확인과 비슷한 시간이 걸리게 해 아이디 존재 여부를 드러내지 않는다.
        틀리면 401, 탈퇴 계정이면 409 ACCOUNT_NOT_ACTIVE.

        Returns:
            LoginResultDto (memberId, role, doctorId, token).
        """
        if not isinstance(login_id, str) or not isinstance(password, str) or not login_id or not password:
            raise ApiError("INVALID_INPUT", "아이디와 비밀번호를 입력하세요.", 400)
        member = MemberDao.find_by_login_id(login_id)
        if member is None:
            _DUMMY_MEMBER.authenticate(password)
            raise ApiError(*_LOGIN_FAILED)
        if not member.authenticate(password):
            raise ApiError(*_LOGIN_FAILED)
        if member.account_status != AccountStatus.ACTIVE.value:
            raise ApiError("ACCOUNT_NOT_ACTIVE", "탈퇴한 계정입니다.", 409)

        doctor_id = MemberDao._find_doctor_id(member.member_id) if member.role == MemberRole.DOCTOR.value else None
        token = AuthService.issue_token(member.member_id, member.role)
        return login_result_dto(member.member_id, member.role, doctor_id, token)

    @staticmethod
    def withdraw(confirm_password) -> None:
        """비밀번호를 다시 확인한 뒤 회원을 탈퇴시키고 확정 예약을 함께 취소한다. 틀리면 401."""
        member_id = AuthService.current_member_id()
        if not isinstance(confirm_password, str) or not confirm_password:
            raise ApiError("INVALID_INPUT", "비밀번호를 입력하세요.", 400)
        member = MemberDao.find_by_id(member_id)
        if member is None or not member.authenticate(confirm_password):
            raise ApiError("UNAUTHORIZED", "비밀번호가 올바르지 않습니다.", 401)
        member.withdraw()
        MemberDao.mark_withdrawn(member.member_id)

    # ---- 내부 함수 ----
    @staticmethod
    def _validate_login_id(login_id) -> None:
        """아이디가 영문·숫자·_ 4~20자가 아니면 400."""
        if not isinstance(login_id, str) or not _LOGIN_ID.fullmatch(login_id):
            raise ApiError("INVALID_INPUT", "아이디는 영문·숫자·_ 4~20자로 입력하세요.", 400)

    @staticmethod
    def _validate_password(password) -> None:
        """비밀번호가 8~64자가 아니면 400."""
        if not isinstance(password, str) or not (_PASSWORD_MIN <= len(password) <= _PASSWORD_MAX):
            raise ApiError("INVALID_INPUT", "비밀번호는 8~64자로 입력하세요.", 400)

    @staticmethod
    def _duplicate() -> ApiError:
        """아이디 중복 오류(409)를 만든다."""
        return ApiError("DUPLICATE_LOGIN_ID", "이미 사용 중인 아이디입니다.", 409)


@bp.post("/members")
def _route_sign_up():
    """POST /api/members — 회원 가입 (201)."""
    body = json_body()
    MemberController.sign_up(body.get("loginId"), body.get("password"))
    return jsonify(success()), 201


@bp.post("/auth/login")
def _route_login():
    """POST /api/auth/login — 로그인."""
    body = json_body()
    return jsonify(MemberController.login(body.get("loginId"), body.get("password")))


@bp.post("/members/me/withdraw")
@jwt_required()
def _route_withdraw():
    """POST /api/members/me/withdraw — 회원 탈퇴 (토큰 필요)."""
    body = json_body()
    MemberController.withdraw(body.get("confirmPassword"))
    return jsonify(success())
