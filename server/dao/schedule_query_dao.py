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
    """의료진·예약 가능 날짜·시간대를 읽기 전용 MySQL 쿼리로 조회한다."""

    @staticmethod
    def find_doctors_by_department(department_id: int) -> list[Doctor]:
        """진료과 소속 의료진을 진료과 이름과 함께 의료진 이름순으로 조회한다."""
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
        """예약 가능한 미래 시간대가 있는 날짜를 중복 없이 오름차순으로 조회한다."""
        return [day for day, _count in ScheduleQueryDao.find_available_date_counts(doctor_id)]

    @staticmethod
    def find_available_date_counts(doctor_id: int) -> list[tuple[date, int]]:
        """예약 가능한 미래 시간대가 있는 날짜와 그날 남은 시간대 수를 오름차순으로 조회한다."""
        now = datetime.now().replace(microsecond=0)
        with transaction() as cur:
            cur.execute(
                "SELECT DATE(start_at) AS day, COUNT(*) AS cnt FROM time_slot "
                "WHERE doctor_id = %s AND status = 'AVAILABLE' AND start_at > %s "
                "GROUP BY DATE(start_at) ORDER BY day",
                (doctor_id, now),
            )
            return [(row["day"], int(row["cnt"])) for row in cur.fetchall()]

    @staticmethod
    def find_available_slots(doctor_id: int, day: date, include_booked: bool = False) -> list[TimeSlot]:
        """지정한 날짜에 현재 시각보다 늦게 시작하는 예약 가능 시간대를 시작 시각순으로 조회한다.

        include_booked 가 True 면 이미 예약된(BOOKED) 시간대도 함께 돌려준다.
        앱이 예약된 시간을 회색으로 보여 주고 누를 수 없게 할 때 쓴다 (예약자 정보는 담지 않는다).
        """
        statuses = "('AVAILABLE', 'BOOKED')" if include_booked else "('AVAILABLE')"
        now = datetime.now().replace(microsecond=0)
        start = datetime.combine(day, time.min)
        end = datetime.combine(day, time.max)
        with transaction() as cur:
            cur.execute(
                "SELECT slot_id, doctor_id, start_at, end_at, status FROM time_slot "
                "WHERE doctor_id = %s AND status IN " + statuses + " "
                "AND start_at > %s AND start_at BETWEEN %s AND %s ORDER BY start_at",
                (doctor_id, now, start, end),
            )
            return [TimeSlot.from_row(row) for row in cur.fetchall()]

    @staticmethod
    def find_my_slots(doctor_id: int) -> list[TimeSlot]:
        """해당 의료진의 오늘 0시 이후 시간대를 예약 상태와 관계없이 시작 시각순으로 조회한다."""
        start = datetime.combine(date.today(), time.min)
        with transaction() as cur:
            cur.execute(
                "SELECT slot_id, doctor_id, start_at, end_at, status FROM time_slot "
                "WHERE doctor_id = %s AND start_at >= %s ORDER BY start_at",
                (doctor_id, start),
            )
            return [TimeSlot.from_row(row) for row in cur.fetchall()]
