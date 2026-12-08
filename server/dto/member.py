"""담당: 고영창 ① | 회원 DTO — LoginResultDto (공통 계약 8장)"""


def login_result_dto(member_id: int, role: str, doctor_id: int | None, token: str) -> dict:
    """LoginResultDto {memberId, role, doctorId(의료진만), token}."""
    return {"memberId": member_id, "role": role, "doctorId": doctor_id, "token": token}
