"""담당: 고영창 (공통) | 열거형 7개 (공통 계약 7장). JSON·DB 모두 대문자 문자열."""
from enum import Enum


class MemberRole(str, Enum):
    USER = "USER"
    DOCTOR = "DOCTOR"
    ADMIN = "ADMIN"


class AccountStatus(str, Enum):
    ACTIVE = "ACTIVE"
    WITHDRAWN = "WITHDRAWN"


class SlotStatus(str, Enum):
    AVAILABLE = "AVAILABLE"
    BOOKED = "BOOKED"


class ReservationStatus(str, Enum):
    CONFIRMED = "CONFIRMED"
    CANCELED = "CANCELED"


class ScheduleAction(str, Enum):
    CREATE = "CREATE"
    UPDATE = "UPDATE"
    DELETE = "DELETE"


class InputType(str, Enum):
    TEXT = "TEXT"
    VOICE = "VOICE"


class AnalysisStatus(str, Enum):
    SUCCESS = "SUCCESS"
    FAILED = "FAILED"
    TIMEOUT = "TIMEOUT"
