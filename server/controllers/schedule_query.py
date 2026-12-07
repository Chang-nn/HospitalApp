"""담당: 최비아 ③ | 의료진 일정 조회 — ScheduleQueryController (공통 계약 9장 ③) — 빈 자리

작업지시서: docs/작업지시서/03_최비아_의료진일정조회.md
- 라우트 함수(_route_*)는 요청 읽기 → Controller 호출 → JSON 응답만 한다.
- 기능 로직은 ScheduleQueryController 의 메서드에, SQL 은 ScheduleQueryDao 에.
- 회원 확인: AuthService.current_member_id() (탈퇴 회원 401), 의료진 확인: AuthService.current_doctor_id() (아니면 403)
"""
from flask import Blueprint, jsonify, request
from flask_jwt_extended import jwt_required

from errors import not_implemented

bp = Blueprint("schedule_query", __name__)


class ScheduleQueryController:
    @staticmethod
    def get_departments() -> list[dict]:
        raise not_implemented()

    @staticmethod
    def get_doctors(department_id: int) -> list[dict]:
        raise not_implemented()

    @staticmethod
    def get_available_dates(doctor_id: int) -> list[str]:
        raise not_implemented()

    @staticmethod
    def get_available_slots(doctor_id: int, day) -> list[dict]:
        raise not_implemented()

    @staticmethod
    def get_my_slots() -> list[dict]:
        raise not_implemented()


@bp.get("/departments")
@jwt_required()
def _route_get_departments():
    return jsonify(ScheduleQueryController.get_departments())


@bp.get("/departments/<int:department_id>/doctors")
@jwt_required()
def _route_get_doctors(department_id: int):
    return jsonify(ScheduleQueryController.get_doctors(department_id))


@bp.get("/doctors/<int:doctor_id>/available-dates")
@jwt_required()
def _route_get_available_dates(doctor_id: int):
    return jsonify(ScheduleQueryController.get_available_dates(doctor_id))


@bp.get("/doctors/<int:doctor_id>/available-slots")
@jwt_required()
def _route_get_available_slots(doctor_id: int):
    return jsonify(ScheduleQueryController.get_available_slots(doctor_id, request.args.get("date")))


@bp.get("/doctors/me/slots")
@jwt_required()
def _route_get_my_slots():
    return jsonify(ScheduleQueryController.get_my_slots())
