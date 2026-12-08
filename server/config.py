"""담당: 고영창 (공통) | 서버 설정 — server/.env 에서 읽는다 (.env는 커밋하지 않는다)"""
import os
from datetime import timedelta
from pathlib import Path

from dotenv import load_dotenv

load_dotenv(Path(__file__).resolve().parent / ".env")


def load_config() -> dict:
    """.env(없으면 기본값)에서 DB·JWT·AI 설정을 읽어 Flask 설정 dict로 돌려준다."""
    return {
        "DB_HOST": os.getenv("DB_HOST", "localhost"),
        "DB_PORT": int(os.getenv("DB_PORT", "3306")),
        "DB_USER": os.getenv("DB_USER", "root"),
        "DB_PASSWORD": os.getenv("DB_PASSWORD", ""),
        "DB_NAME": os.getenv("DB_NAME", "hospital"),
        "TEST_DB_NAME": os.getenv("TEST_DB_NAME", "hospital_test"),
        "JWT_SECRET_KEY": os.getenv("JWT_SECRET_KEY", "dev-only-secret-change-me-0123456789"),
        "JWT_ACCESS_TOKEN_EXPIRES": timedelta(hours=int(os.getenv("JWT_EXPIRES_HOURS", "12"))),
        "AI_API_KEY": os.getenv("AI_API_KEY", ""),
    }
