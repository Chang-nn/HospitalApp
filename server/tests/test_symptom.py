"""담당: 고영창 ② | symptom 시험 (공통 계약 14장)

필수: 토큰 없음 401, 남의 데이터 403(해당 API), 오류 JSON 형식과 code, 기능 알고리즘 시험.
도우미: client, login(client, "user01"), sql("SELECT ...") — tests/conftest.py 참고

②에는 남의 데이터가 없어 403 시험은 없다. 대신 탈퇴 회원 토큰 401을 시험한다.
"""
import logging
import time

import pytest

from controllers.symptom import SymptomAnalysisController
from domain.entities import AnalysisResult, Department
from services.ai_service import EMERGENCY_NOTICE, ExternalAiService

URL = "/api/symptoms/analyze"

# seed.sql 과 같은 진료과 (DB 없이 알고리즘만 시험할 때 쓴다)
DEPTS = [
    Department(1, "내과"),
    Department(2, "이비인후과"),
    Department(3, "정형외과"),
    Department(4, "피부과"),
    Department(5, "소아청소년과"),
]


def _names(result: AnalysisResult) -> list[str]:
    """분석 결과의 진료과 이름 목록."""
    return [d.name for d in result.departments]


def _analyze(text: str, departments=DEPTS) -> AnalysisResult:
    """분석 서비스를 바로 부른다 (DB 없이)."""
    return ExternalAiService.analyze_symptom(text, departments)


def _post(client, headers, text, input_type="TEXT"):
    """증상 분석 API를 호출한다."""
    return client.post(URL, json={"inputType": input_type, "text": text}, headers=headers)


def _error(resp, status, code):
    """오류 응답의 상태 코드·오류 코드·형식을 확인한다."""
    assert resp.status_code == status
    body = resp.get_json()
    assert set(body) == {"error"}
    assert body["error"]["code"] == code
    assert isinstance(body["error"]["message"], str) and body["error"]["message"]


# ---------------------------------------------------------------- 알고리즘 (DB 없음)

@pytest.mark.nodb
@pytest.mark.parametrize("text, top", [
    ("목이 아프고 기침이 나요", "이비인후과"),
    ("콧물이 나고 코가 막혀요", "이비인후과"),
    ("귀가 먹먹하고 이명이 들려요", "이비인후과"),
    ("배가 아프고 설사를 해요", "내과"),
    ("어제부터 열이 나고 몸살 기운이 있어요", "내과"),
    ("허리가 아파서 못 움직이겠어요", "정형외과"),
    ("계단에서 발목을 삐었어요", "정형외과"),
    ("팔에 두드러기가 나고 가려워요", "피부과"),
    ("7살 아이가 열이 나요", "소아청소년과"),
    ("우리 아기가 기침을 해요", "소아청소년과"),
])
def test_top_department_by_keyword_score(text, top):
    """키워드 점수가 가장 높은 진료과가 1순위인지 확인한다."""
    result = _analyze(text)
    assert result.status == "SUCCESS"
    assert _names(result)[0] == top
    assert top in result.reason


@pytest.mark.nodb
def test_child_case_keeps_other_departments():
    """아이 증상이면 소아청소년과가 1순위이고 다른 과도 함께 추천되는지 확인한다."""
    names = _names(_analyze("7살 아이가 열이 나요"))
    assert names[:2] == ["소아청소년과", "내과"]


@pytest.mark.nodb
def test_adult_age_is_not_child():
    """성인 나이는 소아로 보지 않는지 확인한다."""
    assert "소아청소년과" not in _names(_analyze("30살인데 허리가 아파요"))


@pytest.mark.nodb
def test_spacing_does_not_matter():
    """띄어쓰기가 달라도 결과가 같은지 확인한다."""
    assert _names(_analyze("목 이 아 파 요")) == _names(_analyze("목이아파요")) == ["이비인후과"]


@pytest.mark.nodb
def test_negated_symptom_is_not_counted():
    # "기침은 없고" → 기침(내과·이비인후과)은 세지 않는다
    """"~안 아파요" 같은 부정 표현은 점수에 넣지 않는지 확인한다."""
    assert _names(_analyze("기침은 없고 허리가 아파요")) == ["정형외과"]
    assert _names(_analyze("허리는 괜찮은데 무릎이 아파요")) == ["정형외과"]


@pytest.mark.nodb
def test_at_most_three_departments_in_score_order():
    """진료과는 점수 순으로 최대 3개인지 확인한다."""
    result = _analyze("목이 아프고 콧물이 나요. 허리도 아프고 피부가 가려워요. 배도 아파요")
    assert len(result.departments) == 3
    assert _names(result)[0] == "이비인후과"   # 목 통증 3 + 콧물 3 = 6 점


@pytest.mark.nodb
def test_tie_is_ordered_by_department_id():
    # 기침: 내과 1점, 이비인후과 2점 / 어지러움: 내과 1점, 이비인후과 1점 → 이비인후과 3, 내과 2
    """점수가 같으면 진료과 번호 순인지 확인한다."""
    assert _names(_analyze("기침이 나고 어지러워요")) == ["이비인후과", "내과"]
    # 허리 3 = 피부 3 → 번호가 작은 정형외과(3)가 먼저
    assert _names(_analyze("허리가 아프고 피부가 따가워요")) == ["정형외과", "피부과"]


@pytest.mark.nodb
def test_only_departments_in_db():
    """DB에 있는 진료과만 추천하는지 확인한다."""
    without_ent = [d for d in DEPTS if d.name != "이비인후과"]
    result = _analyze("콧물이 나요", without_ent)
    assert result.status == "FAILED"
    assert result.departments == []


@pytest.mark.nodb
def test_unknown_symptom_fails():
    """알 수 없는 증상은 FAILED인지 확인한다."""
    result = _analyze("그냥 기분이 좀 이상해요")
    assert result.status == "FAILED"
    assert result.departments == []
    assert result.emergency is False
    assert "직접 선택" in result.reason


@pytest.mark.nodb
@pytest.mark.parametrize("text", [
    "가슴이 조이듯이 아파요",
    "갑자기 숨이 차고 숨쉬기가 힘들어요",
    "할머니가 쓰러져서 의식이 없어요",
    "한쪽 팔에 마비가 오고 말이 어눌해요",
    "피를 토했어요",
    "아이가 경련을 해요",
])
def test_emergency_expressions(text):
    """응급 표현을 찾아내는지 확인한다."""
    result = _analyze(text)
    assert result.emergency is True
    assert result.reason.startswith(EMERGENCY_NOTICE)
    assert result.status == "SUCCESS"
    assert 1 <= len(result.departments) <= 3


@pytest.mark.nodb
def test_emergency_without_department_recommends_internal_medicine():
    """응급 표현만 있고 맞는 과가 없으면 내과를 추천하는지 확인한다."""
    result = _analyze("가슴이 답답해요")
    assert result.emergency is True
    assert _names(result) == ["내과"]


@pytest.mark.nodb
@pytest.mark.parametrize("text", [
    "가슴 통증은 없고 목이 아파요",
    "숨이 차지는 않아요. 콧물이 나요",
    "기침이 나요",
])
def test_not_emergency(text):
    """응급이 아닌 문장을 응급으로 보지 않는지 확인한다."""
    result = _analyze(text)
    assert result.emergency is False
    assert not result.reason.startswith(EMERGENCY_NOTICE)


# ---------------------------------------------------------------- API

def test_needs_token(client):
    """토큰 없이 분석하면 401인지 확인한다."""
    _error(client.post(URL, json={"inputType": "TEXT", "text": "목이 아파요"}), 401, "UNAUTHORIZED")


def test_withdrawn_member_token_is_401(client, login):
    """탈퇴 회원 토큰으로 분석하면 401인지 확인한다."""
    _error(_post(client, login(client, "withdrawn01"), "목이 아파요"), 401, "UNAUTHORIZED")


def test_analyze_success_format(client, login, sql):
    """성공 응답의 JSON 형식을 확인한다."""
    resp = _post(client, login(client, "user01"), "목이 아프고 기침이 나요")
    assert resp.status_code == 200
    body = resp.get_json()
    assert set(body) == {"status", "departments", "reason", "emergency"}
    assert body["status"] == "SUCCESS"
    assert body["emergency"] is False
    assert isinstance(body["reason"], str)
    db_depts = {r["department_id"]: r["name"] for r in sql("SELECT department_id, name FROM department")}
    assert 1 <= len(body["departments"]) <= 3
    for d in body["departments"]:
        assert set(d) == {"departmentId", "name"}
        assert db_depts[d["departmentId"]] == d["name"]
    assert body["departments"][0]["name"] == "이비인후과"


def test_analyze_voice_input(client, login):
    """음성 입력(VOICE)도 같은 방식으로 분석되는지 확인한다."""
    resp = _post(client, login(client, "user01"), "허리가 너무 아파요", input_type="VOICE")
    assert resp.status_code == 200
    assert resp.get_json()["departments"][0]["name"] == "정형외과"


def test_analyze_emergency(client, login):
    """응급 응답에 119 안내와 emergency=true가 들어가는지 확인한다."""
    body = _post(client, login(client, "user01"), "가슴이 조이고 숨이 차요").get_json()
    assert body["emergency"] is True
    assert body["reason"].startswith(EMERGENCY_NOTICE)


def test_analyze_unknown_symptom_is_200_failed(client, login):
    """분석 실패도 200 + status FAILED로 오는지 확인한다."""
    resp = _post(client, login(client, "user01"), "그냥 기분이 이상해요")
    assert resp.status_code == 200
    body = resp.get_json()
    assert body["status"] == "FAILED"
    assert body["departments"] == []


@pytest.mark.parametrize("body", [
    {"text": "목이 아파요"},                                   # inputType 없음
    {"inputType": "KEYBOARD", "text": "목이 아파요"},
    {"inputType": "text", "text": "목이 아파요"},              # 대문자만
    {"inputType": "TEXT"},                                       # text 없음
    {"inputType": "TEXT", "text": None},
    {"inputType": "TEXT", "text": 123},
    {"inputType": "TEXT", "text": ""},
    {"inputType": "TEXT", "text": "   목   "},                  # 공백 제외 1자
    {"inputType": "TEXT", "text": "가" * 501},
])
def test_invalid_input(client, login, body):
    """입력 방식·글자 수가 틀리면 400인지 확인한다."""
    _error(client.post(URL, json=body, headers=login(client, "user01")), 400, "INVALID_INPUT")


def test_input_boundaries_ok(client, login):
    """공백 제외 2자, 500자 경계값은 통과하는지 확인한다."""
    headers = login(client, "user01")
    assert _post(client, headers, "목 통").status_code == 200          # 공백 제외 2자
    assert _post(client, headers, "가" * 500).status_code == 200       # 500자
    assert _post(client, headers, "  " + "가" * 500 + "  ").status_code == 200   # 앞뒤 공백은 정리


def test_not_json_body(client, login):
    """JSON이 아닌 본문은 400인지 확인한다."""
    resp = client.post(URL, data="목이 아파요", headers=login(client, "user01"))
    _error(resp, 400, "INVALID_INPUT")


def test_timeout_returns_200_timeout(client, login, monkeypatch):
    """분석이 제한 시간을 넘으면 200 + status TIMEOUT인지 확인한다."""
    def slow(text, departments):
        """제한 시간보다 늦게 끝나는 가짜 분석."""
        time.sleep(0.5)
        return AnalysisResult("SUCCESS", "늦은 결과", None, departments[:1], False)

    monkeypatch.setattr(ExternalAiService, "analyze_symptom", staticmethod(slow))
    monkeypatch.setattr(SymptomAnalysisController, "TIMEOUT_SECONDS", 0.05)
    resp = _post(client, login(client, "user01"), "가슴이 답답해요")
    assert resp.status_code == 200
    body = resp.get_json()
    assert body["status"] == "TIMEOUT"
    assert body["departments"] == []
    assert body["emergency"] is True          # 시간 초과여도 응급 표현은 알린다
    assert body["reason"].startswith(EMERGENCY_NOTICE)


def test_service_error_returns_200_failed(client, login, monkeypatch):
    """분석 중 예외가 나도 200 + status FAILED인지 확인한다."""
    def broken(text, departments):
        """항상 예외를 내는 가짜 분석."""
        raise RuntimeError("ai down")

    monkeypatch.setattr(ExternalAiService, "analyze_symptom", staticmethod(broken))
    resp = _post(client, login(client, "user01"), "목이 아파요")
    assert resp.status_code == 200
    body = resp.get_json()
    assert body["status"] == "FAILED"
    assert body["departments"] == []
    assert body["emergency"] is False


def test_recommendation_keeps_db_departments_only(client, login, monkeypatch):
    """분석 결과에서 DB에 없는 과와 중복을 빼고 3개까지만 남기는지 확인한다."""
    def odd(text, departments):
        """없는 과와 중복이 섞인 가짜 분석 결과."""
        fake = [Department(999, "없는과"), departments[1], departments[1], departments[0],
                departments[2], departments[3]]
        return AnalysisResult("SUCCESS", "결과", None, fake, False)

    monkeypatch.setattr(ExternalAiService, "analyze_symptom", staticmethod(odd))
    body = _post(client, login(client, "user01"), "목이 아파요").get_json()
    assert [d["departmentId"] for d in body["departments"]] == [2, 1, 3]   # 없는 과·중복 제외, 최대 3개


def test_success_without_department_becomes_failed(client, login, monkeypatch):
    """성공인데 남는 진료과가 없으면 FAILED로 바꾸는지 확인한다."""
    def empty(text, departments):
        """DB에 없는 과만 돌려주는 가짜 분석 결과."""
        return AnalysisResult("SUCCESS", "결과", None, [Department(999, "없는과")], False)

    monkeypatch.setattr(ExternalAiService, "analyze_symptom", staticmethod(empty))
    body = _post(client, login(client, "user01"), "목이 아파요").get_json()
    assert body["status"] == "FAILED"
    assert body["departments"] == []


def test_symptom_is_not_stored_or_logged(client, login, sql, caplog):
    """증상 문장이 DB와 로그에 남지 않는지 확인한다."""
    tables = ["member", "department", "doctor", "time_slot", "reservation"]
    before = {t: sql(f"SELECT COUNT(*) AS n FROM {t}")[0]["n"] for t in tables}
    secret = "왼쪽무릎비밀증상문장"
    with caplog.at_level(logging.DEBUG):
        assert _post(client, login(client, "user01"), secret).status_code == 200
    after = {t: sql(f"SELECT COUNT(*) AS n FROM {t}")[0]["n"] for t in tables}
    assert before == after
    assert secret not in caplog.text
