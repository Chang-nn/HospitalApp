"""담당: 최비아 ③ | 의료진 일정 조회 — ScheduleQueryController (공통 계약 9장 ③)

작업지시서: docs/작업지시서/03_최비아_의료진일정조회.md
- 라우트 함수(_route_*)는 요청 읽기 → Controller 호출 → JSON 응답만 한다.
- 기능 로직은 ScheduleQueryController 의 메서드에, SQL 은 ScheduleQueryDao 에.
- 회원 확인: AuthService.current_member_id() (탈퇴 회원 401), 의료진 확인: AuthService.current_doctor_id() (아니면 403)
"""
from datetime import date

from flask import Blueprint, jsonify, request
from flask_jwt_extended import jwt_required

from auth.auth_service import AuthService
from dao.common_dao import CommonDao
from dao.schedule_query_dao import ScheduleQueryDao
from dto.common import department_dto, doctor_dto, time_slot_dto
from errors import ApiError

bp = Blueprint("schedule_query", __name__)


class ScheduleQueryController:
    @staticmethod
    def get_departments() -> list[dict]:
        AuthService.current_member_id()
        return [department_dto(item) for item in CommonDao.find_all_departments()]

    @staticmethod
    def get_doctors(department_id: int) -> list[dict]:
        AuthService.current_member_id()
        if CommonDao.find_department(department_id) is None:
            raise ApiError("NOT_FOUND", "진료과를 찾을 수 없습니다.", 404)
        return [doctor_dto(item) for item in ScheduleQueryDao.find_doctors_by_department(department_id)]

    @staticmethod
    def get_available_dates(doctor_id: int) -> list[str]:
        AuthService.current_member_id()
        if CommonDao.find_doctor(doctor_id) is None:
            raise ApiError("NOT_FOUND", "의료진을 찾을 수 없습니다.", 404)
        return [day.isoformat() for day in ScheduleQueryDao.find_available_dates(doctor_id)]

    @staticmethod
    def get_available_slots(doctor_id: int, day: str | None) -> list[dict]:
        AuthService.current_member_id()
        try:
            parsed_day = date.fromisoformat(day or "")
            if parsed_day.isoformat() != day:
                raise ValueError
        except ValueError:
            raise ApiError("INVALID_INPUT", "날짜 형식이 올바르지 않습니다.", 400) from None
        if CommonDao.find_doctor(doctor_id) is None:
            raise ApiError("NOT_FOUND", "의료진을 찾을 수 없습니다.", 404)
        return [time_slot_dto(item) for item in ScheduleQueryDao.find_available_slots(doctor_id, parsed_day)]

    @staticmethod
    def get_my_slots() -> list[dict]:
        doctor_id = AuthService.current_doctor_id()
        return [time_slot_dto(item) for item in ScheduleQueryDao.find_my_slots(doctor_id)]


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
