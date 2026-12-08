"""담당: 이동은 ④ | 예약 조회 결과를 공통 계약의 JSON으로 변환한다."""
from dto.common import iso


def reservation_dto(row: dict) -> dict:
    return {
        "reservationId": row["reservation_id"],
        "slotId": row["slot_id"],
        "doctorId": row["doctor_id"],
        "doctorName": row["doctor_name"],
        "departmentName": row["department_name"],
        "startAt": iso(row["start_at"]),
        "endAt": iso(row["end_at"]),
        "status": row["status"],
    }
