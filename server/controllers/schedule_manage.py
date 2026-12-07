"""담당: 박세진 ⑤ | 의료진 일정 입력 — ScheduleManageController (공통 계약 9장 ⑤) — 빈 자리

작업지시서: docs/작업지시서/05_박세진_의료진일정입력.md
- 라우트 함수(_route_*)는 요청 읽기 → Controller 호출 → JSON 응답만 한다.
- 기능 로직은 ScheduleManageController 의 메서드에, SQL 은 ScheduleManageDao 에.
- 권한: AuthService.check_permission(doctor_id) (ADMIN 전체, DOCTOR 본인만)
"""
from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from errors import json_body, not_implemented

bp = Blueprint("schedule_manage", __name__)


class ScheduleManageController:
    @staticmethod
    def get_existing_slots(doctor_id: int) -> list[dict]:
        raise not_implemented()

    @staticmethod
    def apply_schedule(doctor_id: int, action, slot) -> None:
        raise not_implemented()


@bp.get("/doctors/<int:doctor_id>/slots")
@jwt_required()
def _route_get_existing_slots(doctor_id: int):
    return jsonify(ScheduleManageController.get_existing_slots(doctor_id))


@bp.post("/doctors/<int:doctor_id>/slots")
@jwt_required()
def _route_apply_schedule(doctor_id: int):
    body = json_body()
    ScheduleManageController.apply_schedule(doctor_id, body.get("action"), body.get("slot"))
    return jsonify({"success": True})
