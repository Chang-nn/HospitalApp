"""담당: 모두 (공통) | 여러 기능이 함께 쓰는 조회 (공통 계약 12장)

다른 담당자의 DAO는 부르지 않고, 함께 쓰는 조회는 여기만 쓴다. 더 필요하면 팀에 알리고 여기에 추가한다.
"""
from db import transaction
from domain.entities import Department, Doctor, TimeSlot

_SLOT_SELECT = (
    "SELECT s.slot_id, s.doctor_id, s.start_at, s.end_at, s.status, "
    "       d.name AS doctor_name, d.department_id, p.name AS department_name "
    "FROM time_slot s "
    "JOIN doctor d ON d.doctor_id = s.doctor_id "
    "JOIN department p ON p.department_id = d.department_id "
)


class CommonDao:
    """여러 기능이 함께 쓰는 진료과·의료진·시간대 조회."""
    @staticmethod
    def find_all_departments() -> list[Department]:
        """모든 진료과를 번호 순으로 돌려준다."""
        with transaction() as cur:
            cur.execute("SELECT department_id, name FROM department ORDER BY department_id")
            return [Department.from_row(r) for r in cur.fetchall()]

    @staticmethod
    def find_department(department_id: int) -> Department | None:
        """진료과 1건. 없으면 None."""
        with transaction() as cur:
            cur.execute("SELECT department_id, name FROM department WHERE department_id = %s", (department_id,))
            return Department.from_row(cur.fetchone())

    @staticmethod
    def find_doctor(doctor_id: int) -> Doctor | None:
        """의료진 1건 (진료과 이름 포함). 없으면 None."""
        with transaction() as cur:
            cur.execute(
                "SELECT d.doctor_id, d.name, d.department_id, d.member_id, p.name AS department_name "
                "FROM doctor d JOIN department p ON p.department_id = d.department_id "
                "WHERE d.doctor_id = %s",
                (doctor_id,),
            )
            return Doctor.from_row(cur.fetchone())

    @staticmethod
    def find_slot(slot_id: int) -> TimeSlot | None:
        """시간대 1건 (의료진·진료과 이름 포함)."""
        with transaction() as cur:
            cur.execute(_SLOT_SELECT + "WHERE s.slot_id = %s", (slot_id,))
            return TimeSlot.from_row(cur.fetchone())
