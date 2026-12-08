"""담당: 고영창 (공통) | 열거형 7개 (공통 계약 7장). JSON·DB 모두 대문자 문자열."""
from enum import Enum


class MemberRole(str, Enum):
    """회원 역할: 사용자·의료진·관리자."""
    USER = "USER"
    DOCTOR = "DOCTOR"
    ADMIN = "ADMIN"


class AccountStatus(str, Enum):
    """계정 상태: 사용 중·탈퇴."""
    ACTIVE = "ACTIVE"
    WITHDRAWN = "WITHDRAWN"


class SlotStatus(str, Enum):
    """시간대 상태: 예약 가능·예약됨."""
    AVAILABLE = "AVAILABLE"
    BOOKED = "BOOKED"


class ReservationStatus(str, Enum):
    """예약 상태: 확정·취소."""
    CONFIRMED = "CONFIRMED"
    CANCELED = "CANCELED"


class ScheduleAction(str, Enum):
    """일정 입력 작업: 추가·수정·삭제."""
    CREATE = "CREATE"
    UPDATE = "UPDATE"
    DELETE = "DELETE"


class InputType(str, Enum):
    """증상 입력 방식: 글·음성."""
    TEXT = "TEXT"
    VOICE = "VOICE"


class AnalysisStatus(str, Enum):
    """증상 분석 결과: 성공·실패·시간 초과."""
    SUCCESS = "SUCCESS"
    FAILED = "FAILED"
    TIMEOUT = "TIMEOUT"
