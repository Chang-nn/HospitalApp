"""담당: 고영창 ② | AI 증상 분석 — SymptomInputController, SymptomAnalysisController (공통 계약 9장 ②)

- 🔒 POST /symptoms/analyze  SymptomInputDto → 200 AnalysisResultDto, 400 형식
- 분석 실패·시간 초과도 200 으로 돌려주고 status(FAILED·TIMEOUT)로 구분한다.
- 증상 문장과 분석 결과는 저장하지 않고 로그에도 남기지 않는다.
"""
from concurrent.futures import ThreadPoolExecutor, TimeoutError as FutureTimeout
from datetime import datetime

from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from auth.auth_service import AuthService
from dao.common_dao import CommonDao
from domain.entities import AnalysisResult, Department, SymptomInput
from domain.enums import AnalysisStatus, InputType
from dto.symptom import analysis_result_dto
from errors import ApiError, json_body
from services.ai_service import EMERGENCY_NOTICE, MAX_DEPARTMENTS, ExternalAiService

bp = Blueprint("symptom", __name__)

TEXT_MIN = 2      # 공백 제외 글자 수
TEXT_MAX = 500

# 분석은 별도 스레드에서 돌리고 시간이 넘으면 TIMEOUT 으로 돌려준다 (외부 AI API를 붙여도 같은 방식).
_executor = ThreadPoolExecutor(max_workers=4, thread_name_prefix="symptom-ai")


def _invalid(message: str) -> ApiError:
    """입력 오류(400 INVALID_INPUT)를 만든다."""
    return ApiError("INVALID_INPUT", message, 400)


class SymptomInputController:
    """증상 입력을 확인한다 (클래스 다이어그램 SymptomInputController)."""
    @staticmethod
    def validate_input(input_type, text) -> SymptomInput:
        """입력 방식·문장 확인 → 공백을 정리해 확정한 SymptomInput."""
        if input_type not in (InputType.TEXT.value, InputType.VOICE.value):
            raise _invalid("입력 방식이 올바르지 않습니다.")
        if not isinstance(text, str):
            raise _invalid("증상을 입력해 주세요.")
        symptom = SymptomInput(input_type=input_type)
        confirmed = symptom.confirm(text)
        if len(confirmed.replace(" ", "")) < TEXT_MIN:
            raise _invalid(f"증상을 {TEXT_MIN}자 이상 입력해 주세요.")
        if len(confirmed) > TEXT_MAX:
            raise _invalid(f"증상은 {TEXT_MAX}자 이하로 입력해 주세요.")
        return symptom


class SymptomAnalysisController:
    """증상 분석을 요청하고 결과를 확인·정리한다. 5초가 넘으면 TIMEOUT으로 돌려준다."""
    TIMEOUT_SECONDS = 5.0

    @staticmethod
    def request_analysis(symptom: SymptomInput) -> dict:
        """분석 요청 → 결과 DTO. 실패·시간 초과도 DTO(status)로 돌려준다."""
        departments = CommonDao.find_all_departments()
        text = symptom.confirmed_text
        future = _executor.submit(ExternalAiService.analyze_symptom, text, departments)
        try:
            result = future.result(timeout=SymptomAnalysisController.TIMEOUT_SECONDS)
        except FutureTimeout:
            future.cancel()
            return SymptomAnalysisController.handle_analysis_error(AnalysisStatus.TIMEOUT.value, text)
        except Exception:  # 내용(증상 문장)은 로그에 남기지 않는다
            return SymptomAnalysisController.handle_analysis_error(AnalysisStatus.FAILED.value, text)
        return SymptomAnalysisController.receive_recommendation(result, departments, text)

    @staticmethod
    def receive_recommendation(result: AnalysisResult, departments: list[Department], text: str) -> dict:
        """분석 결과 확인: DB에 있는 진료과만, 중복 없이 1~3개. 없으면 실패로 돌린다."""
        valid = {d.department_id: d for d in departments}
        chosen: list[Department] = []
        for d in result.departments or []:
            if d.department_id in valid and valid[d.department_id] not in chosen:
                chosen.append(valid[d.department_id])
        chosen = chosen[:MAX_DEPARTMENTS]
        if result.status != AnalysisStatus.SUCCESS.value or not chosen:
            if result.status == AnalysisStatus.SUCCESS.value:
                return SymptomAnalysisController.handle_analysis_error(AnalysisStatus.FAILED.value, text)
            return analysis_result_dto(result.status, [], result.reason, bool(result.emergency))
        return analysis_result_dto(result.status, chosen, result.reason, bool(result.emergency))

    @staticmethod
    def handle_analysis_error(status: str, text: str) -> dict:
        """실패·시간 초과 → 진료과 없이 안내 문장. 응급 표현은 그래도 확인해 알린다."""
        if status == AnalysisStatus.TIMEOUT.value:
            reason = "분석 시간이 초과되었습니다. 진료과를 직접 선택해 주세요."
        else:
            reason = "증상을 분석하지 못했습니다. 진료과를 직접 선택해 주세요."
        emergency = ExternalAiService._is_emergency(text)
        if emergency:
            reason = f"{EMERGENCY_NOTICE} {reason}"
        result = AnalysisResult(status=status, reason=reason, analyzed_at=datetime.now(), emergency=emergency)
        return analysis_result_dto(result.status, result.departments, result.reason, result.emergency)


@bp.post("/symptoms/analyze")
@jwt_required()
def _route_analyze():
    """POST /api/symptoms/analyze — 증상 분석 (토큰 필요, 증상 문장은 저장·기록하지 않는다)."""
    AuthService.current_member_id()  # 탈퇴 회원 토큰이면 401
    body = json_body()
    symptom = SymptomInputController.validate_input(body.get("inputType"), body.get("text"))
    return jsonify(SymptomAnalysisController.request_analysis(symptom))
