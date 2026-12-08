"""담당: 박세진 ⑤ | 의료진 일정 입력 Controller

- 의료진의 기존 진료 일정 조회
- 진료 일정 추가, 수정, 삭제 요청 처리
- 의료진 및 관리자 권한 확인
- 날짜 및 시간 입력값 검사
- 일정 중복 및 예약 보호 처리
"""

from datetime import datetime, timedelta

from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from auth.auth_service import AuthService
from dao.common_dao import CommonDao
from dao.schedule_manage_dao import ScheduleManageDao
from domain.entities import TimeSlot
from domain.enums import ScheduleAction
from dto.common import time_slot_dto
from errors import ApiError, json_body


bp = Blueprint("schedule_manage", __name__)


class ScheduleManageController:

    @staticmethod
    def _check_permission(doctor_id: int) -> None:
        """의료진 존재 여부와 접근 권한을 확인한다."""

        # 의료진 존재 여부 확인
        if CommonDao.find_doctor(doctor_id) is None:
            raise ApiError(
                "NOT_FOUND",
                "해당 의료진을 찾을 수 없습니다.",
                404,
            )

        # 의료진은 본인 일정만, 관리자는 모든 일정 관리 가능
        if not AuthService.check_permission(doctor_id):
            raise ApiError(
                "FORBIDDEN",
                "해당 의료진의 일정을 관리할 권한이 없습니다.",
                403,
            )

    @staticmethod
    def _parse_datetime(value) -> datetime:
        """입력받은 날짜시간 문자열을 datetime으로 변환한다."""

        if not isinstance(value, str):
            raise ApiError(
                "INVALID_INPUT",
                "날짜와 시간을 올바르게 입력해 주세요.",
                400,
            )

        try:
            parsed = datetime.fromisoformat(value)

            # 공통 계약의 날짜시간 형식 확인
            if parsed.isoformat(timespec="seconds") != value:
                raise ValueError

            # 시간대 정보와 소수점 이하 초는 허용하지 않는다.
            if parsed.tzinfo is not None or parsed.microsecond != 0:
                raise ValueError

            return parsed

        except (ValueError, TypeError):
            raise ApiError(
                "INVALID_INPUT",
                "날짜시간 형식이 올바르지 않습니다.",
                400,
            )

    @staticmethod
    def _validate_time(
        start_at: datetime,
        end_at: datetime,
    ) -> None:
        """진료 일정의 시작 및 종료 시간을 검사한다."""

        # 시작 시간이 종료 시간보다 앞서야 한다.
        if start_at >= end_at:
            raise ApiError(
                "INVALID_INPUT",
                "종료 시간은 시작 시간보다 늦어야 합니다.",
                400,
            )

        # 시작 날짜와 종료 날짜가 같아야 한다.
        if start_at.date() != end_at.date():
            raise ApiError(
                "INVALID_INPUT",
                "시작 날짜와 종료 날짜는 같아야 합니다.",
                400,
            )

        # 진료 일정은 최대 4시간까지 등록할 수 있다.
        if end_at - start_at > timedelta(hours=4):
            raise ApiError(
                "INVALID_INPUT",
                "진료 시간은 최대 4시간까지 등록할 수 있습니다.",
                400,
            )

        # 과거 시간 및 현재 시간은 등록할 수 없다.
        if start_at <= datetime.now():
            raise ApiError(
                "INVALID_INPUT",
                "현재 시간 이후의 일정만 등록할 수 있습니다.",
                400,
            )

    @staticmethod
    def get_existing_slots(doctor_id: int) -> list[dict]:
        """해당 의료진의 기존 진료 일정을 조회한다."""

        ScheduleManageController._check_permission(doctor_id)

        slots = ScheduleManageDao.find_slots_by_doctor(
            doctor_id
        )

        # Entity를 공통 JSON DTO 형식으로 변환한다.
        return [
            time_slot_dto(slot)
            for slot in slots
        ]

    @staticmethod
    def apply_schedule(doctor_id: int, action, slot) -> None:
        """진료 일정 추가, 수정, 삭제 요청을 처리한다."""

        # 1. 의료진 존재 여부 및 접근 권한 검사
        ScheduleManageController._check_permission(doctor_id)

        # 2. 일정 작업 종류 검사
        try:
            action = ScheduleAction(action)

        except (ValueError, TypeError):
            raise ApiError(
                "INVALID_INPUT",
                "올바르지 않은 일정 작업입니다.",
                400,
            )

        # 3. 요청 데이터 형식 검사
        if not isinstance(slot, dict):
            raise ApiError(
                "INVALID_INPUT",
                "일정 정보가 올바르지 않습니다.",
                400,
            )

        slot_id = None
        start_at = None
        end_at = None

        # 수정 및 삭제에는 기존 일정 번호가 필요하다.
        if action in (
            ScheduleAction.UPDATE,
            ScheduleAction.DELETE,
        ):
            slot_id = slot.get("slotId")

            if type(slot_id) is not int or slot_id <= 0:
                raise ApiError(
                    "INVALID_INPUT",
                    "올바른 일정 번호를 입력해 주세요.",
                    400,
                )

        # 추가 및 수정에는 시작 시간과 종료 시간이 필요하다.
        if action in (
            ScheduleAction.CREATE,
            ScheduleAction.UPDATE,
        ):
            start_at = (
                ScheduleManageController._parse_datetime(
                    slot.get("startAt")
                )
            )

            end_at = (
                ScheduleManageController._parse_datetime(
                    slot.get("endAt")
                )
            )

            ScheduleManageController._validate_time(
                start_at,
                end_at,
            )

        # 4. 기존 일정 존재 여부 및 의료진 일치 여부 검사
        if action in (
            ScheduleAction.UPDATE,
            ScheduleAction.DELETE,
        ):
            existing = CommonDao.find_slot(slot_id)

            if (
                existing is None
                or existing.doctor_id != doctor_id
            ):
                raise ApiError(
                    "NOT_FOUND",
                    "해당 진료 일정을 찾을 수 없습니다.",
                    404,
                )

            # 삭제 시에는 기존 일정 정보를 사용한다.
            if action == ScheduleAction.DELETE:
                start_at = existing.start_at
                end_at = existing.end_at

        # 5. 서버 내부에서 사용할 TimeSlot Entity 생성
        target_slot = TimeSlot(
            slot_id=slot_id,
            doctor_id=doctor_id,
            start_at=start_at,
            end_at=end_at,
        )

        # 6. 시간 중복 및 예약 보호 검사
        if ScheduleManageDao.check_conflict(
            target_slot,
            action,
        ):
            raise ApiError(
                "SCHEDULE_CONFLICT",
                "시간이 겹치거나 예약 기록이 있는 일정입니다.",
                409,
            )

        # 7. 데이터베이스에 일정 변경 사항 반영
        ScheduleManageDao.apply(
            target_slot,
            action,
        )


# 의료진의 기존 일정 조회 API
@bp.get("/doctors/<int:doctor_id>/slots")
@jwt_required()
def _route_get_existing_slots(doctor_id: int):

    return jsonify(
        ScheduleManageController.get_existing_slots(
            doctor_id
        )
    )


# 의료진 일정 추가, 수정, 삭제 API
@bp.post("/doctors/<int:doctor_id>/slots")
@jwt_required()
def _route_apply_schedule(doctor_id: int):

    body = json_body()

    ScheduleManageController.apply_schedule(
        doctor_id,
        body.get("action"),
        body.get("slot"),
    )

    return jsonify({"success": True})