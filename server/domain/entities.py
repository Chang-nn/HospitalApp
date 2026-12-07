"""담당: 고영창 (공통) | Entity — 서버 안에서만 쓴다 (앱으로는 DTO만 보낸다)

DAO는 DB 행(dict)을 from_row()로 Entity로 바꿔 돌려준다.
필드나 메서드가 더 필요하면 팀장에게 요청한다.
"""
from dataclasses import dataclass, fields
from datetime import datetime


class _FromRow:
    @classmethod
    def from_row(cls, row: dict | None):
        if row is None:
            return None
        return cls(**{f.name: row.get(f.name) for f in fields(cls)})


@dataclass
class Member(_FromRow):
    member_id: int
    login_id: str
    password_hash: str
    role: str
    account_status: str
    created_at: datetime | None = None


@dataclass
class Department(_FromRow):
    department_id: int
    name: str


@dataclass
class Doctor(_FromRow):
    doctor_id: int
    name: str
    department_id: int
    member_id: int | None = None
    department_name: str | None = None   # 조회할 때 JOIN 으로 채움


@dataclass
class TimeSlot(_FromRow):
    slot_id: int | None
    doctor_id: int
    start_at: datetime
    end_at: datetime
    status: str = "AVAILABLE"
    doctor_name: str | None = None       # 조회할 때 JOIN 으로 채움
    department_id: int | None = None
    department_name: str | None = None

    def is_available(self, now: datetime) -> bool:
        """예약 가능 = AVAILABLE 이고 시작 시각이 지금보다 뒤 (공통 계약 9장 ③)."""
        return self.status == "AVAILABLE" and self.start_at > now


@dataclass
class Reservation(_FromRow):
    reservation_id: int | None
    member_id: int
    slot_id: int
    status: str = "CONFIRMED"
    created_at: datetime | None = None
    canceled_at: datetime | None = None
