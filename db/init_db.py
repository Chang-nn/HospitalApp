"""담당: 고영창 (공통) | DB 초기화 — 스키마 + 시험 데이터 + 진료 일정 2주치

사용법 (server 폴더의 .env 설정을 읽는다):
    python db/init_db.py --reset                    # 개발 DB (.env의 DB_NAME)
    python db/init_db.py --reset --db hospital_test # 시험 DB

시험 코드(server/tests/conftest.py)는 reset_database()를 직접 불러 매 시험마다 DB를 새로 만든다.
"""
import argparse
import os
import sys
from datetime import date, datetime, time, timedelta
from pathlib import Path

import pymysql

DB_DIR = Path(__file__).resolve().parent
SERVER_DIR = DB_DIR.parent / "server"

# 진료 일정: 오늘부터 14일, 평일, 09:00~12:00, 30분 단위 (공통 계약 11장)
SLOT_DAYS = 14
SLOT_START = time(9, 0)
SLOT_END = time(12, 0)
SLOT_MINUTES = 30


def _read_sql(name: str) -> list[str]:
    """SQL 파일을 문장 단위로 나눈다 (줄 앞 '--' 주석 제거, ';' 기준)."""
    lines = []
    for line in (DB_DIR / name).read_text(encoding="utf-8").splitlines():
        if line.strip().startswith("--"):
            continue
        lines.append(line)
    return [s.strip() for s in "\n".join(lines).split(";") if s.strip()]


def _slot_rows(doctor_ids: list[int], today: date) -> list[tuple]:
    """의료진마다 오늘부터 SLOT_DAYS일(평일만) 09:00~12:00, 30분 단위 시간대 행을 만든다."""
    rows = []
    for offset in range(SLOT_DAYS):
        day = today + timedelta(days=offset)
        if day.weekday() >= 5:  # 토·일 제외
            continue
        cur = datetime.combine(day, SLOT_START)
        end = datetime.combine(day, SLOT_END)
        while cur < end:
            nxt = cur + timedelta(minutes=SLOT_MINUTES)
            for doctor_id in doctor_ids:
                rows.append((doctor_id, cur, nxt))
            cur = nxt
    return rows


def connection_params(database: str | None = None) -> dict:
    """server/.env (없으면 환경변수)에서 접속 정보를 읽는다."""
    try:
        from dotenv import load_dotenv
        load_dotenv(SERVER_DIR / ".env")
    except ImportError:
        pass
    return {
        "host": os.getenv("DB_HOST", "localhost"),
        "port": int(os.getenv("DB_PORT", "3306")),
        "user": os.getenv("DB_USER", "root"),
        "password": os.getenv("DB_PASSWORD", ""),
        "database": database or os.getenv("DB_NAME", "hospital"),
    }


def reset_database(params: dict, today: date | None = None) -> None:
    """테이블을 지우고 다시 만든 뒤 시험 데이터를 넣는다."""
    today = today or date.today()
    conn = pymysql.connect(charset="utf8mb4", autocommit=False, **params)
    try:
        with conn.cursor() as cur:
            for stmt in _read_sql("schema.sql") + _read_sql("seed.sql"):
                cur.execute(stmt)
            cur.execute("SELECT doctor_id FROM doctor ORDER BY doctor_id")
            doctor_ids = [r[0] for r in cur.fetchall()]
            cur.executemany(
                "INSERT INTO time_slot (doctor_id, start_at, end_at, status) VALUES (%s, %s, %s, 'AVAILABLE')",
                _slot_rows(doctor_ids, today),
            )
        conn.commit()
    finally:
        conn.close()


def main() -> int:
    """명령줄 인자를 읽어 DB를 초기화한다. --reset 이 없으면 도움말만 보여 주고 1을 돌려준다."""
    parser = argparse.ArgumentParser(description="DB 초기화")
    parser.add_argument("--reset", action="store_true", help="테이블을 지우고 다시 만든다 (필수)")
    parser.add_argument("--db", help="DB 이름 (기본: .env의 DB_NAME)")
    args = parser.parse_args()
    if not args.reset:
        parser.print_help()
        return 1
    params = connection_params(args.db)
    reset_database(params)
    print(f"'{params['database']}' 초기화 완료 (스키마 + 시험 데이터 + 일정 {SLOT_DAYS}일)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
