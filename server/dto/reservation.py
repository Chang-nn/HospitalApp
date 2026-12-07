"""담당: 이동은 ④ | 예약 DTO — ReservationDto (공통 계약 8장)

필드 (JSON, camelCase):
    reservationId, slotId, doctorId, doctorName, departmentName, startAt, endAt, status

TODO(이동은): Entity/조회 결과 → dict 변환 함수를 만든다. 날짜시간은 dto.common.iso() 를 쓴다.
    def reservation_dto(...) -> dict: ...
"""
