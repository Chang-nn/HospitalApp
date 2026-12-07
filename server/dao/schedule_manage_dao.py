"""담당: 박세진 ⑤ | 의료진 일정 입력 DAO (공통 계약 12장) — 빈 자리

작업지시서: docs/작업지시서/05_박세진_의료진일정입력.md
- time_slot 행 추가·수정·삭제는 ⑤만 한다. reservation 은 읽기만.
- 겹침: 같은 의료진에서 start_at < 새 종료 AND end_at > 새 시작 (경계는 허용).
- 위에 없는 함수가 필요하면 _ 로 시작하는 내부 함수로 만든다.
"""
from domain.entities import TimeSlot
from domain.enums import ScheduleAction


class ScheduleManageDao:
    @staticmethod
    def find_slots_by_doctor(doctor_id: int) -> list[TimeSlot]:
        raise NotImplementedError

    @staticmethod
    def check_conflict(slot: TimeSlot, action: ScheduleAction) -> bool:
        """겹침·예약 보호 위반이면 True."""
        raise NotImplementedError

    @staticmethod
    def apply(slot: TimeSlot, action: ScheduleAction) -> None:
        raise NotImplementedError
