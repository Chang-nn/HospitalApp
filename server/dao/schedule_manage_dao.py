"""담당: 박세진 ⑤ | 의료진 일정 입력 DAO

의료진 진료 일정과 관련된 데이터베이스 처리를 담당한다.

주요 기능:
    - 의료진의 기존 진료 일정 조회
    - 진료 시간 중복 검사
    - 예약 기록이 있는 일정의 수정 및 삭제 방지
    - 진료 일정 추가, 수정, 삭제
    - 트랜잭션 및 행 잠금을 통한 데이터 일관성 유지
    - 데이터베이스 무결성 오류 처리
"""

from datetime import date, datetime, time

from pymysql.err import IntegrityError

from db import transaction
from domain.entities import TimeSlot
from domain.enums import ScheduleAction
from errors import ApiError


class ScheduleManageDao:
    """의료진 진료 일정 관리를 위한 데이터 접근 클래스.

    Controller에서 전달받은 진료 일정 정보를 바탕으로
    MySQL 데이터베이스의 조회 및 변경 작업을 수행한다.

    트랜잭션과 행 잠금을 활용하여 일정 중복 및
    예약 기록과의 충돌을 방지한다.
    """

    @staticmethod
    def find_slots_by_doctor(doctor_id: int) -> list[TimeSlot]:
        """해당 의료진의 오늘 이후 진료 일정을 조회한다.

        오늘 자정을 기준으로 시작 시간이 이후인 일정을
        조회하고 시작 시간 기준 오름차순으로 정렬한다.

        Args:
            doctor_id (int): 조회 대상 의료진의 고유 번호.

        Returns:
            list[TimeSlot]: 의료진의 진료 일정 객체 목록.
                조회된 일정이 없으면 빈 목록을 반환한다.
        """

        # 오늘 날짜의 자정을 조회 기준으로 설정한다.
        today = datetime.combine(date.today(), time.min)

        with transaction() as cur:

            # 해당 의료진의 오늘 이후 일정 조회
            cur.execute(
                """
                SELECT slot_id, doctor_id, start_at, end_at, status
                FROM time_slot
                WHERE doctor_id = %s
                  AND start_at >= %s
                ORDER BY start_at ASC
                """,
                (doctor_id, today),
            )

            # 조회 결과를 TimeSlot Entity로 변환한다.
            return [
                TimeSlot.from_row(row)
                for row in cur.fetchall()
            ]

    @staticmethod
    def _find_owned_slot(cur, slot: TimeSlot):
        """해당 의료진의 일정인지 확인하고 대상 행을 잠근다.

        일정 번호와 의료진 번호가 모두 일치하는
        데이터를 조회하여 다른 의료진의 일정 변경을 방지한다.

        FOR UPDATE를 사용하여 현재 트랜잭션이
        종료될 때까지 대상 행에 잠금을 설정한다.

        Args:
            cur: 데이터베이스 작업을 수행하는 커서.
            slot (TimeSlot): 확인 대상 진료 일정 객체.

        Returns:
            dict: 조회된 진료 일정의 데이터베이스 행.

        Raises:
            ApiError: 해당 의료진의 일정이 존재하지
                않는 경우(404).
        """

        cur.execute(
            """
            SELECT slot_id, doctor_id, status
            FROM time_slot
            WHERE slot_id = %s
              AND doctor_id = %s
            FOR UPDATE
            """,
            (slot.slot_id, slot.doctor_id),
        )

        row = cur.fetchone()

        # 조회 결과가 없으면 일정이 존재하지 않는 것으로 처리
        if row is None:
            raise ApiError(
                "NOT_FOUND",
                "해당 진료 일정을 찾을 수 없습니다.",
                404,
            )

        return row

    @staticmethod
    def _check_conflict(cur, slot: TimeSlot,
                        action: ScheduleAction) -> bool:
        """시간 중복 및 예약 보호 위반을 검사한다.

        수정 및 삭제 요청의 경우 현재 예약 상태와
        기존 예약 기록의 존재 여부를 검사한다.

        추가 및 수정 요청의 경우 동일 의료진의
        다른 진료 일정과 시간이 겹치는지 검사한다.

        Args:
            cur: 데이터베이스 작업을 수행하는 커서.
            slot (TimeSlot): 검사 대상 진료 일정 객체.
            action (ScheduleAction): 일정 변경 작업 종류.

        Returns:
            bool: 충돌 또는 예약 보호 위반이면 True,
                변경 가능한 일정이면 False.

        Raises:
            ApiError: 수정 또는 삭제 대상 일정이
                존재하지 않는 경우(404).
        """

        # 기존 일정의 수정 또는 삭제인 경우
        if action in (
            ScheduleAction.UPDATE,
            ScheduleAction.DELETE,
        ):
            existing = ScheduleManageDao._find_owned_slot(
                cur, slot
            )

            # 현재 예약된 시간대는 변경할 수 없다.
            if existing["status"] == "BOOKED":
                return True

            # 취소된 예약을 포함하여 예약 기록이 있는지 확인한다.
            cur.execute(
                """
                SELECT 1
                FROM reservation
                WHERE slot_id = %s
                LIMIT 1
                FOR UPDATE
                """,
                (slot.slot_id,),
            )

            # 예약 기록이 존재하면 수정 및 삭제를 제한한다.
            if cur.fetchone() is not None:
                return True

        # 일정 추가 및 수정 시 시간 중복을 검사한다.
        if action in (
            ScheduleAction.CREATE,
            ScheduleAction.UPDATE,
        ):

            # 기존 일정과 요청 일정의 시간이 겹치는지 확인한다.
            # 수정 대상 일정 자체는 중복 검사에서 제외한다.
            # 종료 시간과 다음 일정의 시작 시간이 같으면
            # 시간 중복으로 판단하지 않는다.
            cur.execute(
                """
                SELECT 1
                FROM time_slot
                WHERE doctor_id = %s
                  AND start_at < %s
                  AND end_at > %s
                  AND slot_id <> %s
                LIMIT 1
                FOR UPDATE
                """,
                (
                    slot.doctor_id,
                    slot.end_at,
                    slot.start_at,
                    slot.slot_id or 0,
                ),
            )

            # 시간이 겹치는 기존 일정이 존재하는 경우
            if cur.fetchone() is not None:
                return True

        # 모든 충돌 검사 조건을 통과한 경우
        return False

    @staticmethod
    def check_conflict(slot: TimeSlot,
                       action: ScheduleAction) -> bool:
        """일정 변경 요청의 충돌 여부를 사전에 검사한다.

        별도의 트랜잭션에서 내부 충돌 검사 메서드를
        호출하여 시간 중복 및 예약 보호 위반을 확인한다.

        Args:
            slot (TimeSlot): 검사 대상 진료 일정 객체.
            action (ScheduleAction): 일정 변경 작업 종류.

        Returns:
            bool: 충돌이 발생하면 True,
                충돌이 발생하지 않으면 False.

        Raises:
            ApiError: 수정 또는 삭제 대상 일정이
                존재하지 않는 경우.
        """

        with transaction() as cur:
            return ScheduleManageDao._check_conflict(
                cur, slot, action
            )

    @staticmethod
    def apply(slot: TimeSlot,
              action: ScheduleAction) -> None:
        """진료 일정의 추가, 수정, 삭제를 수행한다.

        동일 의료진에 대한 일정 변경 작업을 직렬화하기 위해
        의료진 행에 잠금을 설정한다.

        실제 데이터를 변경하기 직전에 충돌 여부를
        다시 검사하여 사전 검사 이후 발생할 수 있는
        동시 요청 충돌을 방지하도록 한다.

        Args:
            slot (TimeSlot): 변경 대상 진료 일정 객체.
            action (ScheduleAction): 수행할 일정 변경 작업.

        Returns:
            None: 일정 변경 처리 성공.

        Raises:
            ApiError: 올바르지 않은 작업 요청인 경우(400).
            ApiError: 의료진 또는 일정이 존재하지 않는 경우(404).
            ApiError: 시간 중복, 예약 기록 충돌 또는
                데이터베이스 무결성 오류 발생 시(409).
        """

        try:
            with transaction() as cur:

                # 동일 의료진의 일정 변경 요청을 순서대로 처리한다.
                cur.execute(
                    """
                    SELECT doctor_id
                    FROM doctor
                    WHERE doctor_id = %s
                    FOR UPDATE
                    """,
                    (slot.doctor_id,),
                )

                # 의료진 존재 여부 검사
                if cur.fetchone() is None:
                    raise ApiError(
                        "NOT_FOUND",
                        "해당 의료진을 찾을 수 없습니다.",
                        404,
                    )

                # 데이터 변경 직전에 충돌 여부를 다시 검사한다.
                if ScheduleManageDao._check_conflict(
                    cur, slot, action
                ):
                    raise ApiError(
                        "SCHEDULE_CONFLICT",
                        "시간이 겹치거나 예약 기록이 있는 일정입니다.",
                        409,
                    )

                # 1. 일정 추가
                # 새로운 일정의 초기 상태는 AVAILABLE로 설정한다.
                if action == ScheduleAction.CREATE:
                    cur.execute(
                        """
                        INSERT INTO time_slot
                            (doctor_id, start_at, end_at, status)
                        VALUES (%s, %s, %s, 'AVAILABLE')
                        """,
                        (
                            slot.doctor_id,
                            slot.start_at,
                            slot.end_at,
                        ),
                    )

                # 2. 일정 수정
                # 기존 일정 번호를 유지하고 시작 및 종료 시간을 변경한다.
                elif action == ScheduleAction.UPDATE:
                    cur.execute(
                        """
                        UPDATE time_slot
                        SET start_at = %s,
                            end_at = %s
                        WHERE slot_id = %s
                          AND doctor_id = %s
                        """,
                        (
                            slot.start_at,
                            slot.end_at,
                            slot.slot_id,
                            slot.doctor_id,
                        ),
                    )

                # 3. 일정 삭제
                # 충돌 및 예약 보호 검사를 통과한 일정만 삭제한다.
                elif action == ScheduleAction.DELETE:
                    cur.execute(
                        """
                        DELETE FROM time_slot
                        WHERE slot_id = %s
                          AND doctor_id = %s
                        """,
                        (
                            slot.slot_id,
                            slot.doctor_id,
                        ),
                    )

                # 정의되지 않은 일정 변경 작업 처리
                else:
                    raise ApiError(
                        "INVALID_INPUT",
                        "올바르지 않은 일정 작업입니다.",
                        400,
                    )

        # 데이터베이스 무결성 제약조건 위반 처리
        except IntegrityError as exc:
            raise ApiError(
                "SCHEDULE_CONFLICT",
                "다른 일정 또는 예약 기록과 충돌합니다.",
                409,
            ) from exc