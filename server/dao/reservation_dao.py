"""담당: 이동은 ④ | 예약 DAO (공통 계약 12장) — 빈 자리

작업지시서: docs/작업지시서/04_이동은_예약관리.md
- 예약 신청은 한 트랜잭션: time_slot 행을 SELECT ... FOR UPDATE 로 잠근 뒤 확인 → INSERT → BOOKED.
- time_slot 은 status 컬럼만 바꾼다.
- 위에 없는 함수가 필요하면 _ 로 시작하는 내부 함수로 만든다.
"""
from domain.entities import Reservation, TimeSlot


class ReservationDao:
    @staticmethod
    def is_slot_available(slot_id: int) -> bool:
        raise NotImplementedError

    @staticmethod
    def save(reservation: Reservation) -> int:
        raise NotImplementedError

    @staticmethod
    def find_by_id(reservation_id: int):
        raise NotImplementedError

    @staticmethod
    def find_by_member(member_id: int) -> list:
        raise NotImplementedError

    @staticmethod
    def find_changeable_slots(reservation) -> list[TimeSlot]:
        raise NotImplementedError

    @staticmethod
    def update_slot(reservation, new_slot_id: int) -> None:
        raise NotImplementedError

    @staticmethod
    def mark_canceled(reservation) -> None:
        raise NotImplementedError
