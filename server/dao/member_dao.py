"""담당: 고영창 ① | 회원 DAO (공통 계약 12장) — 빈 자리"""
from domain.entities import Member


class MemberDao:
    @staticmethod
    def find_by_login_id(login_id: str) -> Member | None:
        raise NotImplementedError

    @staticmethod
    def find_by_id(member_id: int) -> Member | None:
        raise NotImplementedError

    @staticmethod
    def insert(member: Member) -> int:
        raise NotImplementedError

    @staticmethod
    def mark_withdrawn(member_id: int) -> None:
        """한 트랜잭션: 회원 WITHDRAWN + 확정 예약 CANCELED + 그 시간대 AVAILABLE."""
        raise NotImplementedError
