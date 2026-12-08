"""담당: 고영창 ① | 회원 DAO (공통 계약 12장)"""
from datetime import datetime

from db import transaction
from domain.entities import Member

_MEMBER_COLUMNS = "member_id, login_id, password_hash, role, account_status, created_at"


class MemberDao:
    """회원 테이블 조회·저장."""
    @staticmethod
    def find_by_login_id(login_id: str) -> Member | None:
        """아이디로 회원을 찾는다. 없으면 None."""
        with transaction() as cur:
            cur.execute(f"SELECT {_MEMBER_COLUMNS} FROM member WHERE login_id = %s", (login_id,))
            return Member.from_row(cur.fetchone())

    @staticmethod
    def find_by_id(member_id: int) -> Member | None:
        """회원 번호로 회원을 찾는다. 없으면 None."""
        with transaction() as cur:
            cur.execute(f"SELECT {_MEMBER_COLUMNS} FROM member WHERE member_id = %s", (member_id,))
            return Member.from_row(cur.fetchone())

    @staticmethod
    def insert(member: Member) -> int:
        """새 회원을 저장하고 member_id 를 돌려준다. 아이디 중복이면 pymysql IntegrityError."""
        with transaction() as cur:
            cur.execute(
                "INSERT INTO member (login_id, password_hash, role, account_status) VALUES (%s, %s, %s, %s)",
                (member.login_id, member.password_hash, member.role, member.account_status),
            )
            member.member_id = cur.lastrowid
            return member.member_id

    @staticmethod
    def mark_withdrawn(member_id: int) -> None:
        """한 트랜잭션: 회원 WITHDRAWN + 확정 예약 CANCELED + 그 시간대 AVAILABLE (공통 계약 11장 예외)."""
        now = datetime.now().replace(microsecond=0)
        with transaction() as cur:
            cur.execute("SELECT member_id FROM member WHERE member_id = %s FOR UPDATE", (member_id,))
            cur.execute(
                "UPDATE time_slot s JOIN reservation r ON r.slot_id = s.slot_id "
                "SET s.status = 'AVAILABLE' "
                "WHERE r.member_id = %s AND r.status = 'CONFIRMED'",
                (member_id,),
            )
            cur.execute(
                "UPDATE reservation SET status = 'CANCELED', canceled_at = %s "
                "WHERE member_id = %s AND status = 'CONFIRMED'",
                (now, member_id),
            )
            cur.execute("UPDATE member SET account_status = 'WITHDRAWN' WHERE member_id = %s", (member_id,))

    # ---- 내부 함수 ----
    @staticmethod
    def _find_doctor_id(member_id: int) -> int | None:
        """의료진 계정이면 연결된 doctor_id (로그인 결과용)."""
        with transaction() as cur:
            cur.execute("SELECT doctor_id FROM doctor WHERE member_id = %s", (member_id,))
            row = cur.fetchone()
            return row["doctor_id"] if row else None
