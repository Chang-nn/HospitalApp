"""담당: 고영창 (공통) | 오류 응답 (공통 계약 10장)

오류는 raise ApiError(code, message, status) 로만 낸다. message는 사용자에게 그대로 보여 줄 한국어 문장.
응답: {"error": {"code": "...", "message": "..."}}
"""
import logging

from flask import Flask, jsonify, request
from werkzeug.exceptions import HTTPException

log = logging.getLogger(__name__)


class ApiError(Exception):
    """사용자에게 보여 줄 오류. 공통 오류 처리기가 {"error": {"code", "message"}} 로 바꿔 응답한다."""
    def __init__(self, code: str, message: str, status: int):
        """
        Args:
            code: 오류 코드 (공통 계약 10장, 예: INVALID_INPUT).
            message: 화면에 그대로 보여 줄 한국어 문장.
            status: HTTP 상태 코드.
        """
        super().__init__(message)
        self.code = code
        self.message = message
        self.status = status


def error_response(code: str, message: str, status: int):
    """공통 오류 JSON 응답과 상태 코드를 만든다."""
    return jsonify({"error": {"code": code, "message": message}}), status


def json_body() -> dict:
    """요청 본문 JSON(객체)을 돌려준다. 없거나 객체가 아니면 400."""
    body = request.get_json(silent=True)
    if not isinstance(body, dict):
        raise ApiError("INVALID_INPUT", "요청 형식이 올바르지 않습니다.", 400)
    return body


def register_error_handlers(app: Flask) -> None:
    """ApiError·404·405·그 밖의 HTTP 오류·예상하지 못한 예외를 공통 오류 JSON으로 바꾸는 처리기를 등록한다."""
    @app.errorhandler(ApiError)
    def _api_error(e: ApiError):
        """ApiError → 지정한 code·message·status."""
        return error_response(e.code, e.message, e.status)

    @app.errorhandler(404)
    def _not_found(e):
        """없는 주소 → 404 NOT_FOUND."""
        return error_response("NOT_FOUND", "요청한 주소를 찾을 수 없습니다.", 404)

    @app.errorhandler(405)
    def _not_allowed(e):
        """허용하지 않는 메서드 → 405."""
        return error_response("NOT_FOUND", "요청한 주소를 찾을 수 없습니다.", 405)

    @app.errorhandler(HTTPException)
    def _http(e: HTTPException):
        """그 밖의 HTTP 오류 → 4xx는 INVALID_INPUT, 5xx는 SERVER_ERROR."""
        if e.code and e.code < 500:
            return error_response("INVALID_INPUT", "요청 형식이 올바르지 않습니다.", e.code)
        return error_response("SERVER_ERROR", "서버 오류가 발생했습니다.", e.code or 500)

    @app.errorhandler(Exception)
    def _unexpected(e: Exception):
        # 내부 정보·비밀번호를 응답에 넣지 않는다. 자세한 내용은 서버 로그에만.
        """예상하지 못한 예외 → 500 SERVER_ERROR. 내부 내용은 서버 로그에만 남긴다."""
        log.exception("unexpected error")
        return error_response("SERVER_ERROR", "서버 오류가 발생했습니다.", 500)
