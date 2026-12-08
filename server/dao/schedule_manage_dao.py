"""담당: 박세진 ⑤ | 의료진 일정 입력 DAO

- 의료진의 기존 진료 일정 조회
- 진료 시간 중복 검사
- 예약된 일정의 수정 및 삭제 방지
- 진료 일정 추가, 수정, 삭제
"""

from datetime import date, datetime, time

from pymysql.err import IntegrityError

from db import transaction
from domain.entities import TimeSlot
from domain.enums import ScheduleAction
from errors import ApiError


class ScheduleManageDao:

    @staticmethod
    def find_slots_by_doctor(doctor_id: int) -> list[TimeSlot]:
        """해당 의료진의 오늘 이후 진료 일정을 조회한다."""

        today = datetime.combine(date.today(), time.min)

        with transaction() as cur:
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

            return [
                TimeSlot.from_row(row)
                for row in cur.fetchall()
            ]

    @staticmethod
    def _find_owned_slot(cur, slot: TimeSlot):
        """해당 의료진의 일정인지 확인하고 대상 행을 잠근다."""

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
        """시간 중복 및 예약 보호 위반을 검사한다."""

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

            if cur.fetchone() is not None:
                return True

        # 일정 추가 및 수정 시 시간 중복을 검사한다.
        if action in (
            ScheduleAction.CREATE,
            ScheduleAction.UPDATE,
        ):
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

            if cur.fetchone() is not None:
                return True

        return False

    @staticmethod
    def check_conflict(slot: TimeSlot,
                       action: ScheduleAction) -> bool:
        """겹침 또는 예약 보호 위반이면 True를 반환한다."""

        with transaction() as cur:
            return ScheduleManageDao._check_conflict(
                cur, slot, action
            )

    @staticmethod
    def apply(slot: TimeSlot,
              action: ScheduleAction) -> None:
        """진료 일정의 추가, 수정, 삭제를 수행한다."""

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

                # 일정 추가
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

                # 일정 수정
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

                # 일정 삭제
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

                else:
                    raise ApiError(
                        "INVALID_INPUT",
                        "올바르지 않은 일정 작업입니다.",
                        400,
                    )

        except IntegrityError as exc:
            raise ApiError(
                "SCHEDULE_CONFLICT",
                "다른 일정 또는 예약 기록과 충돌합니다.",
                409,
            ) from exc