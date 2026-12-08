"""담당: 고영창 (공통) | 서버 시작 파일

실행: python app.py  →  http://localhost:5000/api
기능별 Blueprint 등록은 팀장이 미리 해 두었다. 팀원은 이 파일을 수정하지 않는다.
"""
from flask import Flask

from auth.auth_service import init_auth
from config import load_config
from controllers import member, reservation, schedule_manage, schedule_query, symptom
from db import init_db
from errors import register_error_handlers

BLUEPRINTS = [
    member.bp,           # ① 고영창
    symptom.bp,          # ② 고영창
    schedule_query.bp,   # ③ 최비아
    reservation.bp,      # ④ 이동은
    schedule_manage.bp,  # ⑤ 박세진
]


def create_app(overrides: dict | None = None) -> Flask:
    """Flask 앱을 만들고 설정·JWT·DB·오류 처리·기능별 Blueprint(/api)를 등록한다.

    Args:
        overrides: 시험 등에서 덮어쓸 설정 (예: {"DB_NAME": "hospital_test"}).

    Returns:
        설정이 끝난 Flask 앱.
    """
    app = Flask(__name__)
    app.config.update(load_config())
    if overrides:
        app.config.update(overrides)
    app.json.ensure_ascii = False
    app.json.sort_keys = False

    init_auth(app)
    init_db(app)
    register_error_handlers(app)
    for bp in BLUEPRINTS:
        app.register_blueprint(bp, url_prefix="/api")
    return app


if __name__ == "__main__":
    create_app().run(host="0.0.0.0", port=5000, debug=False)
