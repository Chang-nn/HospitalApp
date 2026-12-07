"""담당: 고영창 ② | AI 증상 분석 — SymptomInputController, SymptomAnalysisController (공통 계약 9장 ②) — 빈 자리"""
from flask import Blueprint, jsonify
from flask_jwt_extended import jwt_required

from errors import json_body, not_implemented

bp = Blueprint("symptom", __name__)


class SymptomInputController:
    @staticmethod
    def validate_input(input_type, text) -> str:
        raise not_implemented()


class SymptomAnalysisController:
    @staticmethod
    def request_analysis(text: str) -> dict:
        raise not_implemented()


@bp.post("/symptoms/analyze")
@jwt_required()
def _route_analyze():
    body = json_body()
    text = SymptomInputController.validate_input(body.get("inputType"), body.get("text"))
    return jsonify(SymptomAnalysisController.request_analysis(text))
