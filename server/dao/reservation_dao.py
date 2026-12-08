"""담당: 이동은 ④ | 예약 조회와 시간대 상태 변경."""
from datetime import datetime, timedelta, timezone

from pymysql.err import IntegrityError

from db import transaction
from domain.entities import Reservation, TimeSlot
from errors import ApiError

_KST = timezone(timedelta(hours=9))
_RESERVATION_SELECT = (
    "SELECT r.reservation_id, r.member_id, r.status, s.slot_id, s.doctor_id, "
    "       s.start_at, s.end_at, d.name AS doctor_name, p.name AS department_name "
    "FROM reservation r "
    "JOIN time_slot s ON s.slot_id = r.slot_id "
    "JOIN doctor d ON d.doctor_id = s.doctor_id "
    "JOIN department p ON p.department_id = d.department_id "
)


def _now() -> datetime:
    """MySQL DATETIME과 비교할 수 있도록 현재 한국 시각을 초 단위의 시간대 정보 없는 값으로 반환한다."""
    return datetime.now(_KST).replace(tzinfo=None, microsecond=0)


def _unavailable() -> ApiError:
    """예약할 수 없는 시간대에 사용하는 409 SLOT_UNAVAILABLE 오류를 만든다."""
    return ApiError("SLOT_UNAVAILABLE", "이 시간대는 예약할 수 없습니다.", 409)


def _lock_member(cur, member_id: int) -> None:
    """회원탈퇴와 같은 회원 행을 먼저 잠그고 계정이 활성 상태인지 확인한다."""
    cur.execute("SELECT account_status FROM member WHERE member_id = %s FOR UPDATE", (member_id,))
    member = cur.fetchone()
    if member is None or member["account_status"] != "ACTIVE":
        raise ApiError("UNAUTHORIZED", "다시 로그인해 주세요.", 401)


def _lock_reservation(cur, reservation: dict) -> Reservation:
    """회원 행에 이어 예약 행을 잠그고 예약의 존재와 소유권을 다시 확인한다."""
    _lock_member(cur, reservation["member_id"])
    cur.execute(
        "SELECT reservation_id, member_id, slot_id, status FROM reservation "
        "WHERE reservation_id = %s FOR UPDATE",
        (reservation["reservation_id"],),
    )
    current = Reservation.from_row(cur.fetchone())
    if current is None:
        raise ApiError("NOT_FOUND", "예약을 찾을 수 없습니다.", 404)
    if current.member_id != reservation["member_id"]:
        raise ApiError("FORBIDDEN", "본인의 예약만 처리할 수 있습니다.", 403)
    return current


def _lock_slot(cur, slot_id: int) -> TimeSlot | None:
    """시간대 행을 FOR UPDATE로 조회하고 해당 행이 없으면 None을 반환한다."""
    cur.execute(
        "SELECT slot_id, doctor_id, start_at, end_at, status "
        "FROM time_slot WHERE slot_id = %s FOR UPDATE",
        (slot_id,),
    )
    return TimeSlot.from_row(cur.fetchone())


def _require_mutable(reservation: Reservation, slot: TimeSlot, now: datetime) -> None:
    """예약이 확정 상태이고 시작 시각 전인지 확인한다. 위반하면 400을 발생시킨다."""
    if reservation.status != "CONFIRMED" or slot.start_at <= now:
        raise ApiError("INVALID_INPUT", "취소되었거나 이미 시작한 예약입니다.", 400)


def _require_expected_times(slot: TimeSlot, expected_times: tuple[str, str] | None) -> None:
    """확인 시각이 주어지면 잠근 시간대와 비교하고, 달라졌으면 409를 발생시킨다."""
    if expected_times is None:
        return
    actual_times = (slot.start_at.isoformat(timespec="seconds"), slot.end_at.isoformat(timespec="seconds"))
    if expected_times != actual_times:
        raise ApiError("SLOT_UNAVAILABLE", "진료 시간이 변경되었습니다. 시간을 다시 확인해 주세요.", 409)


def _set_slot_status(cur, slot_id: int, status: str) -> None:
    """현재 트랜잭션에서 지정한 시간대의 상태를 갱신한다."""
    cur.execute("UPDATE time_slot SET status = %s WHERE slot_id = %s", (status, slot_id))


class ReservationDao:
    """예약과 시간대 상태를 일관되게 유지하는 MySQL 조회·변경을 담당한다."""

    @staticmethod
    def is_slot_available(slot_id: int) -> bool:
        """현재 예약 가능 여부를 조회한다. 최종 확정은 행 잠금 후 다시 검사한다."""
        with transaction() as cur:
            cur.execute(
                "SELECT slot_id, doctor_id, start_at, end_at, status FROM time_slot WHERE slot_id = %s",
                (slot_id,),
            )
            slot = TimeSlot.from_row(cur.fetchone())
            return slot is not None and slot.is_available(_now())

    @staticmethod
    def save(reservation: Reservation, expected_times: tuple[str, str] | None = None) -> int:
        """시간대를 잠근 뒤 시각과 상태를 확인하고 예약 생성과 BOOKED 전환을 함께 커밋한다."""
        with transaction() as cur:
            _lock_member(cur, reservation.member_id)
            slot = _lock_slot(cur, reservation.slot_id)
            if slot is None:
                raise ApiError("NOT_FOUND", "시간대를 찾을 수 없습니다.", 404)
            now = _now()
            if not slot.is_available(now):
                raise _unavailable()
            _require_expected_times(slot, expected_times)
            try:
                cur.execute(
                    "INSERT INTO reservation (member_id, slot_id, status, created_at) "
                    "VALUES (%s, %s, 'CONFIRMED', %s)",
                    (reservation.member_id, reservation.slot_id, now),
                )
            except IntegrityError as error:
                if error.args[0] != 1062:
                    raise
                raise _unavailable() from error
            reservation_id = cur.lastrowid
            _set_slot_status(cur, reservation.slot_id, "BOOKED")
            return reservation_id

    @staticmethod
    def find_by_id(reservation_id: int) -> dict | None:
        """예약 ID로 의료진·진료과와 시간대가 결합된 예약 한 건을 조회한다."""
        with transaction() as cur:
            cur.execute(_RESERVATION_SELECT + "WHERE r.reservation_id = %s", (reservation_id,))
            return cur.fetchone()

    @staticmethod
    def find_by_member(member_id: int) -> list[dict]:
        """회원의 확정·취소 예약을 시작 시각 내림차순으로 조회한다."""
        with transaction() as cur:
            cur.execute(
                _RESERVATION_SELECT + "WHERE r.member_id = %s ORDER BY s.start_at DESC, r.reservation_id DESC",
                (member_id,),
            )
            return list(cur.fetchall())

    @staticmethod
    def find_changeable_slots(reservation: dict) -> list[TimeSlot]:
        """같은 의료진의 미래 가용 시간대 중 현재 시간대를 제외해 조회한다."""
        with transaction() as cur:
            cur.execute(
                "SELECT slot_id, doctor_id, start_at, end_at, status FROM time_slot "
                "WHERE doctor_id = %s AND slot_id <> %s AND status = 'AVAILABLE' AND start_at > %s "
                "ORDER BY start_at, slot_id",
                (reservation["doctor_id"], reservation["slot_id"], _now()),
            )
            return [TimeSlot.from_row(row) for row in cur.fetchall()]

    @staticmethod
    def update_slot(
        reservation: dict, new_slot_id: int, expected_times: tuple[str, str] | None = None,
    ) -> dict:
        """두 시간대를 ID 오름차순으로 잠그고 예약과 두 시간대 상태를 함께 변경한다."""
        with transaction() as cur:
            current = _lock_reservation(cur, reservation)
            slots = {slot_id: _lock_slot(cur, slot_id) for slot_id in sorted({current.slot_id, new_slot_id})}
            old_slot = slots[current.slot_id]
            new_slot = slots[new_slot_id]
            now = _now()
            _require_mutable(current, old_slot, now)
            if new_slot is None:
                raise ApiError("NOT_FOUND", "시간대를 찾을 수 없습니다.", 404)
            if (new_slot_id == current.slot_id or new_slot.doctor_id != old_slot.doctor_id
                    or not new_slot.is_available(now)):
                raise _unavailable()
            _require_expected_times(new_slot, expected_times)
            try:
                cur.execute(
                    "UPDATE reservation SET slot_id = %s WHERE reservation_id = %s",
                    (new_slot_id, current.reservation_id),
                )
            except IntegrityError as error:
                if error.args[0] != 1062:
                    raise
                raise _unavailable() from error
            _set_slot_status(cur, current.slot_id, "AVAILABLE")
            _set_slot_status(cur, new_slot_id, "BOOKED")
            cur.execute(_RESERVATION_SELECT + "WHERE r.reservation_id = %s", (current.reservation_id,))
            return cur.fetchone()

    @staticmethod
    def mark_canceled(reservation: dict) -> None:
        """예약 취소 상태·시각과 시간대의 AVAILABLE 전환을 함께 기록한다."""
        with transaction() as cur:
            current = _lock_reservation(cur, reservation)
            slot = _lock_slot(cur, current.slot_id)
            now = _now()
            _require_mutable(current, slot, now)
            cur.execute(
                "UPDATE reservation SET status = 'CANCELED', canceled_at = %s WHERE reservation_id = %s",
                (now, current.reservation_id),
            )
            _set_slot_status(cur, current.slot_id, "AVAILABLE")
