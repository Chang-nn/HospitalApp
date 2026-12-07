"""담당: 이동은 ④ | 예약 관리 — ReservationController (공통 계약 9장 ④) — 빈 자리

작업지시서: docs/작업지시서/04_이동은_예약관리.md
- 라우트 함수(_route_*)는 요청 읽기 → Controller 호출 → JSON 응답만 한다.
- 기능 로직은 ReservationController 의 메서드에, SQL 은 ReservationDao 에.
- 회원 ID는 AuthService.current_member_id() 로만 얻는다.
"""
from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from errors import json_body, not_implemented

bp = Blueprint("reservation", __name__)


class ReservationController:
    @staticmethod
    def check_availability(slot_id: int) -> dict:
        raise not_implemented()

    @staticmethod
    def confirm_reservation(slot_id) -> dict:
        raise not_implemented()

    @staticmethod
    def get_my_reservations() -> list[dict]:
        raise not_implemented()

    @staticmethod
    def get_changeable_slots(reservation_id: int) -> list[dict]:
        raise not_implemented()

    @staticmethod
    def change_reservation(reservation_id: int, new_slot_id) -> dict:
        raise not_implemented()

    @staticmethod
    def cancel_reservation(reservation_id: int) -> None:
        raise not_implemented()


@bp.get("/slots/<int:slot_id>/availability")
@jwt_required()
def _route_check_availability(slot_id: int):
    return jsonify(ReservationController.check_availability(slot_id))


@bp.post("/reservations")
@jwt_required()
def _route_confirm_reservation():
    body = json_body()
    return jsonify(ReservationController.confirm_reservation(body.get("slotId"))), 201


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
    return jsonify(ReservationController.change_reservation(reservation_id, body.get("slotId")))


@bp.post("/reservations/<int:reservation_id>/cancel")
@jwt_required()
def _route_cancel_reservation(reservation_id: int):
    ReservationController.cancel_reservation(reservation_id)
    return jsonify({"success": True})
