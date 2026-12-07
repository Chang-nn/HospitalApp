"""담당: 고영창 (공통) | 공통 DTO — 진료과·의료진·시간대 (공통 계약 8장)

Entity → JSON(dict, camelCase) 변환. 날짜시간은 "2026-12-10T09:00:00" (시간대 표기 없음).
"""
from datetime import date, datetime

from domain.entities import Department, Doctor, TimeSlot


def iso(value: datetime | date | None) -> str | None:
    if value is None:
        return None
    if isinstance(value, datetime):
        return value.replace(microsecond=0).isoformat()
    return value.isoformat()


def success() -> dict:
    return {"success": True}


def department_dto(d: Department) -> dict:
    return {"departmentId": d.department_id, "name": d.name}


def doctor_dto(d: Doctor) -> dict:
    return {
        "doctorId": d.doctor_id,
        "name": d.name,
        "departmentId": d.department_id,
        "departmentName": d.department_name,
    }


def time_slot_dto(s: TimeSlot) -> dict:
    return {
        "slotId": s.slot_id,
        "doctorId": s.doctor_id,
        "startAt": iso(s.start_at),
        "endAt": iso(s.end_at),
        "status": s.status,
    }
