"""담당: 고영창 (공통) | 공통 DTO — 진료과·의료진·시간대 (공통 계약 8장)

Entity → JSON(dict, camelCase) 변환. 날짜시간은 "2026-12-10T09:00:00" (시간대 표기 없음).
"""
from datetime import date, datetime

from domain.entities import Department, Doctor, TimeSlot


def iso(value: datetime | date | None) -> str | None:
    """날짜·날짜시간을 "2026-12-10" / "2026-12-10T09:00:00" 문자열로 바꾼다 (초 아래 버림, None은 None)."""
    if value is None:
        return None
    if isinstance(value, datetime):
        return value.replace(microsecond=0).isoformat()
    return value.isoformat()


def success() -> dict:
    """본문이 따로 없는 성공 응답 {"success": true}."""
    return {"success": True}


def department_dto(d: Department) -> dict:
    """DepartmentDto {departmentId, name}."""
    return {"departmentId": d.department_id, "name": d.name}


def doctor_dto(d: Doctor) -> dict:
    """DoctorDto {doctorId, name, departmentId, departmentName}."""
    return {
        "doctorId": d.doctor_id,
        "name": d.name,
        "departmentId": d.department_id,
        "departmentName": d.department_name,
    }


def time_slot_dto(s: TimeSlot) -> dict:
    """TimeSlotDto {slotId, doctorId, startAt, endAt, status}."""
    return {
        "slotId": s.slot_id,
        "doctorId": s.doctor_id,
        "startAt": iso(s.start_at),
        "endAt": iso(s.end_at),
        "status": s.status,
    }
