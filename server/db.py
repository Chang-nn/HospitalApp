"""담당: 고영창 (공통) | DB 연결

사용법:
    from db import transaction
    with transaction() as cur:
        cur.execute("SELECT ... WHERE id = %s", (some_id,))   # 값은 항상 %s 자리표시자로
        row = cur.fetchone()                                   # dict 로 돌려준다

정상 종료하면 커밋, 예외가 나면 롤백한다. 한 번의 with 가 하나의 트랜잭션이다.
"""
from contextlib import contextmanager

import pymysql
from pymysql.cursors import DictCursor

_params: dict = {}


def init_db(app) -> None:
    """앱 설정에서 DB 접속 정보를 읽어 둔다. create_app()이 한 번 부른다."""
    _params.clear()
    _params.update(
        host=app.config["DB_HOST"],
        port=app.config["DB_PORT"],
        user=app.config["DB_USER"],
        password=app.config["DB_PASSWORD"],
        database=app.config["DB_NAME"],
    )


def connection_params() -> dict:
    """현재 DB 접속 정보의 복사본을 돌려준다 (시험 DB 초기화용)."""
    return dict(_params)


@contextmanager
def transaction():
    """연결 하나를 열어 커서를 빌려준다. 정상 종료면 커밋, 예외면 롤백 후 다시 던진다."""
    conn = pymysql.connect(charset="utf8mb4", cursorclass=DictCursor, autocommit=False, **_params)
    try:
        with conn.cursor() as cur:
            yield cur
        conn.commit()
    except BaseException:
        conn.rollback()
        raise
    finally:
        conn.close()
