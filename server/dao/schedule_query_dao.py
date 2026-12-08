"""담당: 최비아 ③ | 의료진 일정 조회 DAO (공통 계약 12장)

작업지시서: docs/작업지시서/03_최비아_의료진일정조회.md
- 읽기만 한다. 값은 %s 자리표시자로만 넣는다.
- "예약 가능" = status = 'AVAILABLE' 이고 start_at > 지금. 결과는 오름차순.
- 위에 없는 함수가 필요하면 _ 로 시작하는 내부 함수로 만든다.
"""
from datetime import date, datetime, time

from db import transaction
from domain.entities import Doctor, TimeSlot


class ScheduleQueryDao:
    @staticmethod
    def find_doctors_by_department(department_id: int) -> list[Doctor]:
        with transaction() as cur:
            cur.execute(
                "SELECT d.doctor_id, d.name, d.department_id, d.member_id, p.name AS department_name "
                "FROM doctor d JOIN department p ON p.department_id = d.department_id "
                "WHERE d.department_id = %s ORDER BY d.name, d.doctor_id",
                (department_id,),
            )
            return [Doctor.from_row(row) for row in cur.fetchall()]

    @staticmethod
    def find_available_dates(doctor_id: int) -> list[date]:
        now = datetime.now().replace(microsecond=0)
        with transaction() as cur:
            cur.execute(
                "SELECT DISTINCT DATE(start_at) AS day FROM time_slot "
                "WHERE doctor_id = %s AND status = 'AVAILABLE' AND start_at > %s ORDER BY day",
                (doctor_id, now),
            )
            return [row["day"] for row in cur.fetchall()]

    @staticmethod
    def find_available_slots(doctor_id: int, day: date) -> list[TimeSlot]:
        now = datetime.now().replace(microsecond=0)
        start = datetime.combine(day, time.min)
        end = datetime.combine(day, time.max)
        with transaction() as cur:
            cur.execute(
                "SELECT slot_id, doctor_id, start_at, end_at, status FROM time_slot "
                "WHERE doctor_id = %s AND status = 'AVAILABLE' "
                "AND start_at > %s AND start_at BETWEEN %s AND %s ORDER BY start_at",
                (doctor_id, now, start, end),
            )
            return [TimeSlot.from_row(row) for row in cur.fetchall()]

    @staticmethod
    def find_my_slots(doctor_id: int) -> list[TimeSlot]:
        """상태 무관, 오늘 0시 이후."""
        start = datetime.combine(date.today(), time.min)
        with transaction() as cur:
            cur.execute(
                "SELECT slot_id, doctor_id, start_at, end_at, status FROM time_slot "
                "WHERE doctor_id = %s AND start_at >= %s ORDER BY start_at",
                (doctor_id, start),
            )
            return [TimeSlot.from_row(row) for row in cur.fetchall()]
