"""담당: 고영창 ② | 증상 분석 DTO — AnalysisResultDto (공통 계약 8장)"""
from domain.entities import Department
from dto.common import department_dto


def analysis_result_dto(status: str, departments: list[Department], reason: str | None, emergency: bool) -> dict:
    """AnalysisResultDto {status, departments, reason, emergency}."""
    return {
        "status": status,
        "departments": [department_dto(d) for d in departments],
        "reason": reason,
        "emergency": emergency,
    }
