"""담당: 이동은 ④ | 예약 관리 API (공통 계약 9장 ④)."""
from datetime import datetime, timedelta, timezone

from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from auth.auth_service import AuthService
from dao.common_dao import CommonDao
from dao.reservation_dao import ReservationDao
from domain.entities import Reservation
from dto.common import iso, time_slot_dto
from dto.reservation import reservation_dto
from errors import ApiError, json_body

bp = Blueprint("reservation", __name__)
_KST = timezone(timedelta(hours=9))
_MISSING = object()


def _slot_id(value) -> int:
    """요청 값이 DB의 양수 BIGINT 시간대 ID인지 확인하고, 형식 오류는 400으로 반환한다."""
    if type(value) is not int or not 0 < value <= 2**63 - 1:
        raise ApiError("INVALID_INPUT", "올바른 시간대를 선택해 주세요.", 400)
    return value


def _expected_times(start_at, end_at) -> tuple[str, str] | None:
    """시각 쌍을 검증한다. 두 키 생략은 허용하고 명시적인 null은 형식 오류로 처리한다."""
    if start_at is _MISSING and end_at is _MISSING:
        return None
    if start_at is _MISSING or end_at is _MISSING:
        raise ApiError("INVALID_INPUT", "확인한 시작 시각과 종료 시각을 함께 보내 주세요.", 400)
    try:
        for value in (start_at, end_at):
            parsed = datetime.fromisoformat(value)
            if parsed.tzinfo is not None or iso(parsed) != value:
                raise ValueError
    except (TypeError, ValueError) as error:
        raise ApiError("INVALID_INPUT", "시간대의 날짜와 시각 형식이 올바르지 않습니다.", 400) from error
    return start_at, end_at


def _find_slot(slot_id: int):
    """시간대와 의료진 정보를 조회하고, 해당 시간대가 없으면 404를 발생시킨다."""
    slot = CommonDao.find_slot(slot_id)
    if slot is None:
        raise ApiError("NOT_FOUND", "시간대를 찾을 수 없습니다.", 404)
    return slot


def _own_reservation(reservation_id: int) -> dict:
    """예약의 존재를 먼저 확인하고, 현재 회원의 예약이 아니면 403을 발생시킨다."""
    member_id = AuthService.current_member_id()
    reservation = ReservationDao.find_by_id(reservation_id)
    if reservation is None:
        raise ApiError("NOT_FOUND", "예약을 찾을 수 없습니다.", 404)
    if reservation["member_id"] != member_id:
        raise ApiError("FORBIDDEN", "본인의 예약만 처리할 수 있습니다.", 403)
    return reservation


def _can_change(reservation: dict) -> bool:
    """한국 시각 기준으로 아직 시작하지 않은 확정 예약인지 확인한다."""
    now = datetime.now(_KST).replace(tzinfo=None)
    return reservation["status"] == "CONFIRMED" and reservation["start_at"] > now


class ReservationController:
    """JWT 회원과 요청 값을 확인하고 조회 결과를 계약 v2.2의 JSON으로 변환한다."""

    @staticmethod
    def check_availability(slot_id: int) -> dict:
        """예약 가능 여부와 화면에 표시할 의료진·시각 정보를 반환한다."""
        AuthService.current_member_id()
        slot = _find_slot(slot_id)
        return {
            "available": ReservationDao.is_slot_available(slot_id),
            "slotId": slot.slot_id,
            "doctorId": slot.doctor_id,
            "doctorName": slot.doctor_name,
            "departmentName": slot.department_name,
            "startAt": iso(slot.start_at),
            "endAt": iso(slot.end_at),
        }

    @staticmethod
    def confirm_reservation(slot_id, start_at=_MISSING, end_at=_MISSING) -> dict:
        """현재 회원의 예약을 만들고 사용자가 확인한 시각을 DAO로 전달한다."""
        member_id = AuthService.current_member_id()
        slot_id = _slot_id(slot_id)
        _find_slot(slot_id)
        expected_times = _expected_times(start_at, end_at)
        reservation_id = ReservationDao.save(Reservation(None, member_id, slot_id), expected_times)
        return reservation_dto(ReservationDao.find_by_id(reservation_id))

    @staticmethod
    def get_my_reservations() -> list[dict]:
        """취소 이력을 포함한 본인 예약을 시작 시각 내림차순으로 반환한다."""
        member_id = AuthService.current_member_id()
        return [reservation_dto(row) for row in ReservationDao.find_by_member(member_id)]

    @staticmethod
    def get_changeable_slots(reservation_id: int) -> list[dict]:
        """본인의 유효한 예약에서 같은 의료진의 다른 가용 시간대를 조회한다."""
        reservation = _own_reservation(reservation_id)
        if not _can_change(reservation):
            return []
        return [time_slot_dto(slot) for slot in ReservationDao.find_changeable_slots(reservation)]

    @staticmethod
    def change_reservation(
        reservation_id: int, new_slot_id, start_at=_MISSING, end_at=_MISSING,
    ) -> dict:
        """예약 소유권을 확인한 뒤 대상 시간대로 변경하고 갱신된 예약을 반환한다."""
        reservation = _own_reservation(reservation_id)
        expected_times = _expected_times(start_at, end_at)
        return reservation_dto(ReservationDao.update_slot(reservation, _slot_id(new_slot_id), expected_times))

    @staticmethod
    def cancel_reservation(reservation_id: int) -> None:
        """본인 예약을 취소하고 해당 시간대를 다시 예약 가능하게 한다."""
        ReservationDao.mark_canceled(_own_reservation(reservation_id))


@bp.get("/slots/<int:slot_id>/availability")
@jwt_required()
def _route_check_availability(slot_id: int):
    """시간대의 예약 가능 여부와 의료진·진료과·시각 정보를 JSON으로 반환한다."""
    return jsonify(ReservationController.check_availability(slot_id))


@bp.post("/reservations")
@jwt_required()
def _route_confirm_reservation():
    """JSON 본문에서 시간대와 확인 시각을 읽어 예약을 확정하고 HTTP 201로 응답한다."""
    body = json_body()
    return jsonify(ReservationController.confirm_reservation(
        body.get("slotId"), body.get("startAt", _MISSING), body.get("endAt", _MISSING),
    )), 201


@bp.get("/reservations/me")
@jwt_required()
def _route_get_my_reservations():
    """인증된 회원의 확정·취소 예약 목록을 JSON으로 반환한다."""
    return jsonify(ReservationController.get_my_reservations())


@bp.get("/reservations/<int:reservation_id>/changeable-slots")
@jwt_required()
def _route_get_changeable_slots(reservation_id: int):
    """지정한 예약에서 선택할 수 있는 대체 시간대를 JSON으로 반환한다."""
    return jsonify(ReservationController.get_changeable_slots(reservation_id))


@bp.put("/reservations/<int:reservation_id>")
@jwt_required()
def _route_change_reservation(reservation_id: int):
    """JSON 본문의 대상 시간대와 확인 시각으로 예약을 변경하고 결과를 반환한다."""
    body = json_body()
    return jsonify(ReservationController.change_reservation(
        reservation_id, body.get("slotId"), body.get("startAt", _MISSING), body.get("endAt", _MISSING),
    ))


@bp.post("/reservations/<int:reservation_id>/cancel")
@jwt_required()
def _route_cancel_reservation(reservation_id: int):
    """지정한 예약을 취소하고 성공 여부를 JSON으로 반환한다."""
    ReservationController.cancel_reservation(reservation_id)
    return jsonify({"success": True})
