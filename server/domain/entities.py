"""담당: 모두 (공통) | Entity — 서버 안에서만 쓴다 (앱으로는 DTO만 보낸다)

DAO는 DB 행(dict)을 from_row()로 Entity로 바꿔 돌려준다.
필드나 메서드가 더 필요하면 팀에 알리고 추가한다.
"""
from dataclasses import dataclass, field, fields
from datetime import datetime

import bcrypt


class _FromRow:
    """DB 행(dict)을 Entity로 바꾸는 from_row()를 제공한다."""
    @classmethod
    def from_row(cls, row: dict | None):
        """행의 키 중 이 클래스 필드와 같은 이름만 골라 객체를 만든다. 행이 None이면 None."""
        if row is None:
            return None
        return cls(**{f.name: row.get(f.name) for f in fields(cls)})


@dataclass
class Member(_FromRow):
    """회원 (비밀번호는 bcrypt 해시만 보관)."""
    member_id: int | None
    login_id: str
    password_hash: str
    role: str
    account_status: str
    created_at: datetime | None = None

    @classmethod
    def create(cls, login_id: str, password: str, role: str = "USER") -> "Member":
        """새 회원 (비밀번호는 bcrypt 해시로만 보관)."""
        hashed = bcrypt.hashpw(password.encode("utf-8"), bcrypt.gensalt()).decode("ascii")
        return cls(member_id=None, login_id=login_id, password_hash=hashed,
                   role=role, account_status="ACTIVE")

    def authenticate(self, password: str) -> bool:
        """입력한 비밀번호가 저장된 해시와 맞으면 True."""
        return bcrypt.checkpw(password.encode("utf-8"), self.password_hash.encode("ascii"))

    def withdraw(self) -> None:
        """계정 상태를 WITHDRAWN으로 바꾼다 (DB 반영은 MemberDao.mark_withdrawn)."""
        self.account_status = "WITHDRAWN"


@dataclass
class Department(_FromRow):
    """진료과."""
    department_id: int
    name: str


@dataclass
class Doctor(_FromRow):
    """의료진. 의료진 계정이면 member_id가 연결된다."""
    doctor_id: int
    name: str
    department_id: int
    member_id: int | None = None
    department_name: str | None = None   # 조회할 때 JOIN 으로 채움


@dataclass
class TimeSlot(_FromRow):
    """의료진 진료 시간대 (30분 등). status는 AVAILABLE 또는 BOOKED."""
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
class SymptomInput:
    """증상 입력 (②). DB에 저장하지 않는다."""
    input_type: str
    confirmed_text: str | None = None

    def confirm(self, text: str) -> str:
        """앞뒤·중복 공백을 정리한 문장을 확정한다."""
        self.confirmed_text = " ".join(text.split())
        return self.confirmed_text


@dataclass
class AnalysisResult:
    """증상 분석 결과 (②). DB에 저장하지 않고 로그에도 남기지 않는다."""
    status: str
    reason: str | None
    analyzed_at: datetime
    departments: list[Department] = field(default_factory=list)
    emergency: bool = False


@dataclass
class Reservation(_FromRow):
    """예약. status는 CONFIRMED 또는 CANCELED."""
    reservation_id: int | None
    member_id: int
    slot_id: int
    status: str = "CONFIRMED"
    created_at: datetime | None = None
    canceled_at: datetime | None = None
