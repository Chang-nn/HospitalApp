"""담당: 고영창 (공통) | 오류 응답 (공통 계약 10장)

오류는 raise ApiError(code, message, status) 로만 낸다. message는 사용자에게 그대로 보여 줄 한국어 문장.
응답: {"error": {"code": "...", "message": "..."}}
"""
import logging

from flask import Flask, jsonify, request
from werkzeug.exceptions import HTTPException

log = logging.getLogger(__name__)


class ApiError(Exception):
    def __init__(self, code: str, message: str, status: int):
        super().__init__(message)
        self.code = code
        self.message = message
        self.status = status


def error_response(code: str, message: str, status: int):
    return jsonify({"error": {"code": code, "message": message}}), status


def not_implemented() -> ApiError:
    """첫 커밋의 빈 자리 전용. 담당자가 구현하면 사라져야 한다."""
    return ApiError("NOT_IMPLEMENTED", "아직 구현되지 않은 기능입니다.", 501)


def json_body() -> dict:
    """요청 본문 JSON(객체)을 돌려준다. 없거나 객체가 아니면 400."""
    body = request.get_json(silent=True)
    if not isinstance(body, dict):
        raise ApiError("INVALID_INPUT", "요청 형식이 올바르지 않습니다.", 400)
    return body


def register_error_handlers(app: Flask) -> None:
    @app.errorhandler(ApiError)
    def _api_error(e: ApiError):
        return error_response(e.code, e.message, e.status)

    @app.errorhandler(404)
    def _not_found(e):
        return error_response("NOT_FOUND", "요청한 주소를 찾을 수 없습니다.", 404)

    @app.errorhandler(405)
    def _not_allowed(e):
        return error_response("NOT_FOUND", "요청한 주소를 찾을 수 없습니다.", 405)

    @app.errorhandler(HTTPException)
    def _http(e: HTTPException):
        if e.code and e.code < 500:
            return error_response("INVALID_INPUT", "요청 형식이 올바르지 않습니다.", e.code)
        return error_response("SERVER_ERROR", "서버 오류가 발생했습니다.", e.code or 500)

    @app.errorhandler(Exception)
    def _unexpected(e: Exception):
        # 내부 정보·비밀번호를 응답에 넣지 않는다. 자세한 내용은 서버 로그에만.
        log.exception("unexpected error")
        return error_response("SERVER_ERROR", "서버 오류가 발생했습니다.", 500)
