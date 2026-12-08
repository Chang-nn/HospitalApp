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
    """JWT 회원·의료진을 확인하고 진료과·의료진·예약 가능 일정 조회 결과를 계약 JSON으로 변환한다."""

    @staticmethod
    def get_departments() -> list[dict]:
        """활성 회원에 대해 전체 진료과를 조회해 응답 데이터로 반환한다."""
        AuthService.current_member_id()
        return [department_dto(item) for item in CommonDao.find_all_departments()]

    @staticmethod
    def get_doctors(department_id: int) -> list[dict]:
        """진료과의 존재 여부를 확인하고 소속 의료진 목록을 반환한다."""
        AuthService.current_member_id()
        if CommonDao.find_department(department_id) is None:
            raise ApiError("NOT_FOUND", "진료과를 찾을 수 없습니다.", 404)
        return [doctor_dto(item) for item in ScheduleQueryDao.find_doctors_by_department(department_id)]

    @staticmethod
    def get_available_dates(doctor_id: int, with_count: bool = False) -> list:
        """의료진의 예약 가능 날짜를 ISO 날짜 문자열 목록으로 반환한다.

        with_count 가 True 면 [{"date": "2026-12-10", "availableCount": 5}, …] 처럼 그날 남은 시간대 수를 함께 준다.
        """
        AuthService.current_member_id()
        if CommonDao.find_doctor(doctor_id) is None:
            raise ApiError("NOT_FOUND", "의료진을 찾을 수 없습니다.", 404)
        if with_count:
            return [{"date": day.isoformat(), "availableCount": count}
                    for day, count in ScheduleQueryDao.find_available_date_counts(doctor_id)]
        return [day.isoformat() for day in ScheduleQueryDao.find_available_dates(doctor_id)]

    @staticmethod
    def get_available_slots(doctor_id: int, day: str | None, include_booked: bool = False) -> list[dict]:
        """날짜 형식과 의료진의 존재 여부를 확인하고 해당 날짜의 예약 가능 시간대를 반환한다.

        include_booked 가 True 면 이미 예약된 시간대(status = BOOKED)도 함께 반환한다.
        """
        AuthService.current_member_id()
        try:
            parsed_day = date.fromisoformat(day or "")
            if parsed_day.isoformat() != day:
                raise ValueError
        except ValueError:
            raise ApiError("INVALID_INPUT", "날짜 형식이 올바르지 않습니다.", 400) from None
        if CommonDao.find_doctor(doctor_id) is None:
            raise ApiError("NOT_FOUND", "의료진을 찾을 수 없습니다.", 404)
        return [time_slot_dto(item) for item in ScheduleQueryDao.find_available_slots(doctor_id, parsed_day, include_booked)]

    @staticmethod
    def get_my_slots() -> list[dict]:
        """로그인한 의료진의 오늘 0시 이후 일정을 예약 상태와 관계없이 반환한다."""
        doctor_id = AuthService.current_doctor_id()
        return [time_slot_dto(item) for item in ScheduleQueryDao.find_my_slots(doctor_id)]


@bp.get("/departments")
@jwt_required()
def _route_get_departments():
    """진료과 목록을 JSON으로 응답한다."""
    return jsonify(ScheduleQueryController.get_departments())


@bp.get("/departments/<int:department_id>/doctors")
@jwt_required()
def _route_get_doctors(department_id: int):
    """경로의 진료과 ID에 해당하는 의료진 목록을 JSON으로 응답한다."""
    return jsonify(ScheduleQueryController.get_doctors(department_id))


@bp.get("/doctors/<int:doctor_id>/available-dates")
@jwt_required()
def _route_get_available_dates(doctor_id: int):
    """경로의 의료진 ID에 해당하는 예약 가능 날짜 목록을 JSON으로 응답한다.

    withCount=true 를 붙이면 날짜마다 남은 시간대 수(availableCount)를 함께 준다.
    """
    with_count = request.args.get("withCount", "false").lower() == "true"
    return jsonify(ScheduleQueryController.get_available_dates(doctor_id, with_count))


@bp.get("/doctors/<int:doctor_id>/available-slots")
@jwt_required()
def _route_get_available_slots(doctor_id: int):
    """경로의 의료진 ID와 쿼리의 날짜를 전달해 예약 가능 시간대를 JSON으로 응답한다.

    includeBooked=true 를 붙이면 이미 예약된 시간대도 status=BOOKED 로 함께 준다.
    """
    include_booked = request.args.get("includeBooked", "false").lower() == "true"
    return jsonify(ScheduleQueryController.get_available_slots(doctor_id, request.args.get("date"), include_booked))


@bp.get("/doctors/me/slots")
@jwt_required()
def _route_get_my_slots():
    """로그인한 의료진의 본인 일정 목록을 JSON으로 응답한다."""
    return jsonify(ScheduleQueryController.get_my_slots())
