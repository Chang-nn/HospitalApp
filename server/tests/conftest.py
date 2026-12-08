"""담당: 고영창 (공통) | 시험 공통 준비 (공통 계약 14장)

- 시험은 실제 MySQL 의 시험용 DB(.env 의 TEST_DB_NAME, 기본 hospital_test)로 한다.
- 시험 함수 하나마다 스키마·시험 데이터를 새로 만든다 → 시험끼리 서로 영향을 주지 않는다.
- DB가 필요 없는 시험에는 @pytest.mark.nodb 를 붙인다.

도우미 (시험 함수 인자로 받아 쓴다):
    client                      Flask 시험 클라이언트
    login(client, "user01")     → {"Authorization": "Bearer ..."} (비밀번호 없이 토큰 발급)
    sql("SELECT ...", (값,))     → 행(dict) 목록. 시험 안에서 데이터를 직접 바꾸거나 확인할 때
"""
import sys
from pathlib import Path

import pymysql
import pytest

SERVER_DIR = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(SERVER_DIR))
sys.path.insert(0, str(SERVER_DIR.parent / "db"))

import init_db as dbinit  # noqa: E402  (db/init_db.py)
from app import create_app  # noqa: E402
from auth.auth_service import AuthService  # noqa: E402
from config import load_config  # noqa: E402
from db import connection_params, transaction  # noqa: E402


@pytest.fixture(scope="session")
def app():
    """시험 DB(이름이 _test로 끝나야 함)를 쓰는 앱. 시험 전체에서 하나만 만든다."""
    test_db = load_config()["TEST_DB_NAME"]
    if not test_db.endswith("_test"):
        pytest.exit("TEST_DB_NAME 은 '_test' 로 끝나야 합니다 (개발 DB를 지우지 않도록).")
    return create_app({"TESTING": True, "DB_NAME": test_db})


@pytest.fixture(autouse=True)
def _fresh_db(request, app):
    """시험마다 시험 DB를 지우고 시험 데이터로 다시 만든다 (nodb 표시 시험은 건너뜀)."""
    if request.node.get_closest_marker("nodb"):
        yield
        return
    try:
        dbinit.reset_database(connection_params())
    except pymysql.err.OperationalError as e:
        pytest.fail(
            "시험 DB에 연결할 수 없습니다. MySQL 실행 여부, server/.env 의 DB_PASSWORD, "
            f"'{connection_params()['database']}' DB 생성 여부를 확인하세요. ({e.args[0]})",
            pytrace=False,
        )
    yield


@pytest.fixture
def client(app):
    """API 요청을 보내는 Flask 시험 클라이언트."""
    return app.test_client()


@pytest.fixture
def login(app):
    """시험 계정 아이디로 Authorization 헤더를 만드는 함수를 돌려준다."""
    def _login(client, login_id: str) -> dict:
        """아이디에 해당하는 회원의 토큰으로 {"Authorization": "Bearer ..."} 를 만든다."""
        with transaction() as cur:
            cur.execute("SELECT member_id, role FROM member WHERE login_id = %s", (login_id,))
            row = cur.fetchone()
        assert row is not None, f"시험 계정 '{login_id}' 이 없습니다 (docs/시험계정.md)"
        with app.app_context():
            token = AuthService.issue_token(row["member_id"], row["role"])
        return {"Authorization": f"Bearer {token}"}

    return _login


@pytest.fixture
def sql():
    """시험 DB에 SQL을 실행하고 결과 행 목록을 돌려주는 함수를 돌려준다."""
    def _sql(query: str, params: tuple = ()) -> list[dict]:
        """SQL을 한 트랜잭션으로 실행하고 결과 행(dict) 목록을 돌려준다."""
        with transaction() as cur:
            cur.execute(query, params)
            return list(cur.fetchall())

    return _sql
