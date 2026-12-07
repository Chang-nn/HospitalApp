"""담당: 최비아 ③ | 의료진 일정 조회 DAO (공통 계약 12장) — 빈 자리

작업지시서: docs/작업지시서/03_최비아_의료진일정조회.md
- 읽기만 한다. 값은 %s 자리표시자로만 넣는다.
- "예약 가능" = status = 'AVAILABLE' 이고 start_at > 지금. 결과는 오름차순.
- 위에 없는 함수가 필요하면 _ 로 시작하는 내부 함수로 만든다.
"""
from datetime import date

from domain.entities import Doctor, TimeSlot


class ScheduleQueryDao:
    @staticmethod
    def find_doctors_by_department(department_id: int) -> list[Doctor]:
        raise NotImplementedError

    @staticmethod
    def find_available_dates(doctor_id: int) -> list[date]:
        raise NotImplementedError

    @staticmethod
    def find_available_slots(doctor_id: int, day: date) -> list[TimeSlot]:
        raise NotImplementedError

    @staticmethod
    def find_my_slots(doctor_id: int) -> list[TimeSlot]:
        """상태 무관, 오늘 0시 이후."""
        raise NotImplementedError
