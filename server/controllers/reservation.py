"""담당: 이동은 ④ | 예약 관리 API (공통 계약 9장 ④)."""
from datetime import datetime, timedelta, timezone
from urllib.parse import quote

from flask import Blueprint, jsonify, request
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


def _slot_id(value) -> int:
    if type(value) is not int or not 0 < value <= 2**63 - 1:
        raise ApiError("INVALID_INPUT", "올바른 시간대를 선택해 주세요.", 400)
    return value


def _expected_times(start_at: str | None, end_at: str | None) -> tuple[str, str] | None:
    if start_at is None and end_at is None:
        return None
    if not start_at or not end_at:
        raise ApiError("INVALID_INPUT", "확인한 시작 시각과 종료 시각을 함께 보내 주세요.", 400)
    try:
        if any(iso(datetime.fromisoformat(value)) != value for value in (start_at, end_at)):
            raise ValueError
    except ValueError as error:
        raise ApiError("INVALID_INPUT", "시간대의 날짜와 시각 형식이 올바르지 않습니다.", 400) from error
    return start_at, end_at


def _find_slot(slot_id: int):
    slot = CommonDao.find_slot(slot_id)
    if slot is None:
        raise ApiError("NOT_FOUND", "시간대를 찾을 수 없습니다.", 404)
    return slot


def _own_reservation(reservation_id: int) -> dict:
    member_id = AuthService.current_member_id()
    reservation = ReservationDao.find_by_id(reservation_id)
    if reservation is None:
        raise ApiError("NOT_FOUND", "예약을 찾을 수 없습니다.", 404)
    if reservation["member_id"] != member_id:
        raise ApiError("FORBIDDEN", "본인의 예약만 처리할 수 있습니다.", 403)
    return reservation


def _can_change(reservation: dict) -> bool:
    now = datetime.now(_KST).replace(tzinfo=None)
    return reservation["status"] == "CONFIRMED" and reservation["start_at"] > now


class ReservationController:
    @staticmethod
    def check_availability(slot_id: int) -> dict:
        AuthService.current_member_id()
        slot = _find_slot(slot_id)
        return {
            "available": ReservationDao.is_slot_available(slot_id),
            "slot": slot,
        }

    @staticmethod
    def confirm_reservation(slot_id, start_at: str | None = None, end_at: str | None = None) -> dict:
        member_id = AuthService.current_member_id()
        slot_id = _slot_id(slot_id)
        _find_slot(slot_id)
        expected_times = _expected_times(start_at, end_at)
        reservation_id = ReservationDao.save(Reservation(None, member_id, slot_id), expected_times)
        return reservation_dto(ReservationDao.find_by_id(reservation_id))

    @staticmethod
    def get_my_reservations() -> list[dict]:
        member_id = AuthService.current_member_id()
        return [reservation_dto(row) for row in ReservationDao.find_by_member(member_id)]

    @staticmethod
    def get_changeable_slots(reservation_id: int) -> list[dict]:
        reservation = _own_reservation(reservation_id)
        if not _can_change(reservation):
            return []
        return [time_slot_dto(slot) for slot in ReservationDao.find_changeable_slots(reservation)]

    @staticmethod
    def change_reservation(
        reservation_id: int, new_slot_id, start_at: str | None = None, end_at: str | None = None,
    ) -> dict:
        reservation = _own_reservation(reservation_id)
        expected_times = _expected_times(start_at, end_at)
        return reservation_dto(ReservationDao.update_slot(reservation, _slot_id(new_slot_id), expected_times))

    @staticmethod
    def cancel_reservation(reservation_id: int) -> None:
        ReservationDao.mark_canceled(_own_reservation(reservation_id))


@bp.get("/slots/<int:slot_id>/availability")
@jwt_required()
def _route_check_availability(slot_id: int):
    result = ReservationController.check_availability(slot_id)
    slot = result["slot"]
    response = jsonify({"available": result["available"]})
    # slotId만 받은 앱이 확정 전에 보여 줄 정보. 계약의 JSON 본문은 그대로 보낸다.
    response.headers["X-Slot-Doctor"] = quote(slot.doctor_name, safe="")
    response.headers["X-Slot-Department"] = quote(slot.department_name, safe="")
    response.headers["X-Slot-Start-At"] = iso(slot.start_at)
    response.headers["X-Slot-End-At"] = iso(slot.end_at)
    return response


@bp.post("/reservations")
@jwt_required()
def _route_confirm_reservation():
    body = json_body()
    return jsonify(ReservationController.confirm_reservation(
        body.get("slotId"), request.headers.get("X-Slot-Start-At"), request.headers.get("X-Slot-End-At"),
    )), 201


@bp.get("/reservations/me")
@jwt_required()
def _route_get_my_reservations():
    return jsonify(ReservationController.get_my_reservations())


@bp.get("/reservations/<int:reservation_id>/changeable-slots")
@jwt_required()
def _route_get_changeable_slots(reservation_id: int):
    return jsonify(ReservationController.get_changeable_slots(reservation_id))


@bp.put("/reservations/<int:reservation_id>")
@jwt_required()
def _route_change_reservation(reservation_id: int):
    body = json_body()
    return jsonify(ReservationController.change_reservation(
        reservation_id, body.get("slotId"), request.headers.get("X-Slot-Start-At"), request.headers.get("X-Slot-End-At"),
    ))


@bp.post("/reservations/<int:reservation_id>/cancel")
@jwt_required()
def _route_cancel_reservation(reservation_id: int):
    ReservationController.cancel_reservation(reservation_id)
    return jsonify({"success": True})
