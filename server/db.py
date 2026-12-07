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
    _params.clear()
    _params.update(
        host=app.config["DB_HOST"],
        port=app.config["DB_PORT"],
        user=app.config["DB_USER"],
        password=app.config["DB_PASSWORD"],
        database=app.config["DB_NAME"],
    )


def connection_params() -> dict:
    return dict(_params)


@contextmanager
def transaction():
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
