"""담당: 고영창 ② | 증상 분석 서비스 (ExternalAiService)

규칙 기반(키워드 점수)으로 진료과를 고르고 응급 표현을 감지한다. 외부 AI API는 이후 선택.
증상 문장과 분석 결과는 저장하지 않고 로그에도 남기지 않는다.

알고리즘
1. 문장의 공백을 모두 지운다 ("목이 아파요" → "목이아파요"). 띄어쓰기가 달라도 같은 표현으로 본다.
2. 진료과별 규칙(정규식, 점수)을 문장에 맞춰 본다. 규칙 하나는 여러 번 나와도 한 번만 센다.
   바로 뒤에 부정 표현("은 없어요", "는 괜찮아요" 등)이 오면 세지 않는다.
3. 어린이 표현("아이가", "7살" 등)이 있으면 소아청소년과를 1순위로 올린다.
4. 점수 > 0 인 진료과를 점수 높은 순(같으면 진료과 번호 순)으로 최대 3개 고른다.
   DB에 없는 진료과는 고르지 않는다.
5. 응급 표현(가슴 통증, 호흡 곤란, 의식 저하 등)이 있으면 emergency = True,
   reason 앞에 "응급 상황이면 119 또는 응급실을 이용하세요."를 붙인다.
   응급인데 맞는 진료과가 없으면 내과를 추천한다.
6. 맞는 규칙이 하나도 없으면 FAILED (앱은 "진료과 직접 선택"으로 안내).
"""
import re
from datetime import datetime

from domain.entities import AnalysisResult, Department
from domain.enums import AnalysisStatus

MAX_DEPARTMENTS = 3
EMERGENCY_NOTICE = "응급 상황이면 119 또는 응급실을 이용하세요."
_DISCLAIMER = "이 결과는 참고용이며, 정확한 진단은 의료진과 상담하세요."
_FALLBACK_DEPARTMENT = "내과"
_CHILD_DEPARTMENT = "소아청소년과"

# 맞은 표현 바로 뒤에 오면 "없다"는 뜻으로 보고 세지 않는다 (예: "기침은 없고", "허리는 괜찮아요").
_NEGATION = re.compile(r"(은|는|이|가|도|을|를)?(없|안[나느들아오]|않|괜찮|아니)")

_PAIN = r"아[프파픔]|쑤시|쑤셔|살살|뒤틀"   # 배 아픈 표현

# (진료과 이름, 보여 줄 증상 이름, 정규식, 점수). 정규식은 공백을 지운 문장에 맞춘다.
_RULES: list[tuple[str, str, str, int]] = [
    # 내과
    ("내과", "발열", r"(발열|고열|미열|열(이|도)?(나|있|많|높|오르|올라)|체온(이)?(높|올라))", 2),
    ("내과", "오한·몸살", r"(오한|몸살|으슬으슬)", 2),
    ("내과", "복통", r"(복통|배(가|도)?(" + _PAIN + r")|속(이)?(쓰리|쓰려|안좋))", 3),
    ("내과", "설사", r"설사", 3),
    ("내과", "구토·메스꺼움", r"(구토|토했|토할|토를|메스꺼|울렁거|구역질)", 3),
    ("내과", "소화불량", r"(소화(가)?(불량|안되|안돼|잘안)|체했|체한|더부룩)", 3),
    ("내과", "변비", r"변비", 2),
    ("내과", "두통", r"(두통|머리(가)?(아[프파픔]|지끈|띵))", 2),
    ("내과", "어지러움", r"(어지러|어지럼)", 1),
    ("내과", "피로", r"(피로|피곤|무기력|기운(이)?없)", 1),
    ("내과", "기침", r"기침", 1),
    ("내과", "혈압·혈당", r"(혈압|당뇨|혈당)", 3),
    # 이비인후과
    ("이비인후과", "목 통증",
     r"(인후통|목(이|도|구멍)?(아[프파픔]|따가|따끔|칼칼|간질|부었|부어|잠겼|잠겨|쉬었|쉬어)|침(을)?삼킬때)", 3),
    ("이비인후과", "기침", r"기침", 2),
    ("이비인후과", "가래", r"가래", 2),
    ("이비인후과", "코막힘", r"(코(가)?(막|맹맹)|비염|축농증)", 3),
    ("이비인후과", "콧물", r"콧물", 3),
    ("이비인후과", "재채기", r"재채기", 2),
    ("이비인후과", "코피", r"코피", 2),
    ("이비인후과", "귀 증상",
     r"(귀(가|에서|에|속)?(아[프파픔]|먹먹|울리|울려|가려|소리|물)|이명|귓|중이염)", 3),
    ("이비인후과", "편도", r"편도", 3),
    ("이비인후과", "목소리 변화", r"(목소리|쉰소리)", 2),
    ("이비인후과", "어지러움", r"(빙빙|어지러|어지럼)", 1),
    # 정형외과
    ("정형외과", "허리 통증", r"허리", 3),
    ("정형외과", "무릎 통증", r"무릎", 3),
    ("정형외과", "어깨 통증", r"어깨", 3),
    ("정형외과", "손목·발목", r"(손목|발목|팔꿈치|손가락|발가락)", 3),
    ("정형외과", "관절 통증", r"관절", 3),
    ("정형외과", "골절", r"(골절|뼈(가|에)?(부러|금|아[프파픔]))", 3),
    ("정형외과", "삠", r"(삐었|삐끗|접질|염좌)", 3),
    ("정형외과", "목 결림", r"(뒷목|목)(이|도)?(뻐근|결리|결려|안돌아|돌리)", 3),
    ("정형외과", "담 결림", r"담(이)?(걸|결)", 3),
    ("정형외과", "근육통", r"(근육|근육통)", 2),
    ("정형외과", "타박상", r"(타박|멍(이)?들|넘어졌|넘어져|부딪)", 2),
    ("정형외과", "저림", r"(저리|저림|저려)", 2),
    # 피부과
    ("피부과", "피부 증상", r"피부", 3),
    ("피부과", "가려움", r"(가려|가렵|간지러|간지럽)", 3),
    ("피부과", "두드러기·발진", r"(두드러기|발진|뾰루지)", 3),
    ("피부과", "여드름", r"여드름", 3),
    ("피부과", "습진·아토피", r"(습진|아토피)", 3),
    ("피부과", "무좀", r"무좀", 3),
    ("피부과", "물집", r"물집", 2),
    ("피부과", "붉은 반점", r"(반점|붉은점|빨간점|빨갛게|울긋불긋)", 2),
    ("피부과", "각질", r"각질", 2),
    ("피부과", "탈모", r"(탈모|머리(카락)?(이|가)?(빠|많이빠))", 3),
]

# 어린이 표현 — 있으면 소아청소년과를 1순위로 (15세 이하 나이만 센다: "30살"은 어른)
_CHILD = re.compile(
    r"(아이(가|는|도|의|를|한테)|아기|애기|우리애|유아|영아|신생아|어린이|초등|유치원|소아|"
    r"우리(아들|딸)|(아들|딸)(이|아이)|(?<!\d)(1[0-5]|[1-9])(살|세)(?!대)|"
    r"[한두세네]살|(다섯|여섯|일곱|여덟|아홉|열)살)"
)

# 응급 표현 (공통 계약 9장 ②)
_EMERGENCY: list[str] = [
    r"(흉통|가슴(이|에|이좀)?(통증|아[프파픔]|조이|조여|답답|짓눌|쥐어짜|터질))",
    r"(호흡곤란|숨(이|을)?(안쉬어|못쉬|막히|막혀|가쁘|가빠|차[요서고]|쉬기(가)?(힘|어려)))",
    r"(의식(이|을)?(없|저하|잃|흐려)|기절|실신|정신(을)?잃|쓰러졌|쓰러져)",
    r"(마비|발음(이)?(어눌|이상)|말(이)?어눌|얼굴(이|한쪽)?(비뚤|돌아갔))",
    r"(경련|발작)",
    r"(피를토|토혈|각혈|객혈|피가(멈추지|안멈|계속나)|대량출혈|심한출혈)",
    r"(극심한|참을수없는|갑자기심한)(두통|복통|통증)",
    r"(자살|죽고싶)",
]

_COMPILED_RULES = [(dept, label, re.compile(p), w) for dept, label, p, w in _RULES]
_COMPILED_EMERGENCY = [re.compile(p) for p in _EMERGENCY]


class ExternalAiService:
    """증상 문장으로 진료과를 추천한다.

    지금은 서버 안의 규칙(키워드 점수·부정 표현·소아·응급 표현)으로 분석한다.
    외부 AI API로 바꿀 때도 이 클래스의 메서드 모양은 그대로 둔다.
    """
    @staticmethod
    def analyze_symptom(text: str, departments: list[Department]) -> AnalysisResult:
        """증상 문장 → 추천 진료과(DB에 있는 것만, 최대 3개)와 응급 여부."""
        compact = _compact(text)
        by_name = {d.name: d for d in departments}
        emergency = ExternalAiService._is_emergency(text)

        scores: dict[str, int] = {}
        labels: dict[str, list[tuple[int, str]]] = {}
        for dept, label, pattern, weight in _COMPILED_RULES:
            if dept in by_name and _matches(pattern, compact):
                scores[dept] = scores.get(dept, 0) + weight
                labels.setdefault(dept, []).append((weight, label))

        child = _CHILD_DEPARTMENT in by_name and _matches(_CHILD, compact)
        if child:
            top_other = max(scores.values(), default=0)
            scores[_CHILD_DEPARTMENT] = max(scores.get(_CHILD_DEPARTMENT, 0), top_other + 1)

        if not scores and emergency and _FALLBACK_DEPARTMENT in by_name:
            scores[_FALLBACK_DEPARTMENT] = 1

        ranked = sorted(scores, key=lambda name: (-scores[name], by_name[name].department_id))
        chosen = [by_name[name] for name in ranked[:MAX_DEPARTMENTS]]
        now = datetime.now()

        if not chosen:
            reason = "증상에서 알맞은 진료과를 찾지 못했습니다. 진료과를 직접 선택해 주세요."
            if emergency:
                reason = f"{EMERGENCY_NOTICE} {reason}"
            return AnalysisResult(AnalysisStatus.FAILED.value, reason, now, [], emergency)

        return AnalysisResult(
            status=AnalysisStatus.SUCCESS.value,
            reason=_reason(chosen, labels, child, emergency),
            analyzed_at=now,
            departments=chosen,
            emergency=emergency,
        )

    @staticmethod
    def _is_emergency(text: str) -> bool:
        """응급 표현(가슴 통증·호흡 곤란·의식 저하 등)이 있으면 True."""
        compact = _compact(text)
        return any(_matches(p, compact) for p in _COMPILED_EMERGENCY)


def _compact(text: str) -> str:
    """공백을 모두 지우고 소문자로 바꾼다 (띄어쓰기와 상관없이 찾기 위해)."""
    return re.sub(r"\s+", "", text).lower()


def _matches(pattern: re.Pattern, compact: str) -> bool:
    """부정 표현이 바로 뒤에 붙지 않은 곳이 한 군데라도 있으면 True."""
    for m in pattern.finditer(compact):
        if not _NEGATION.match(compact, m.end()):
            return True
    return False


def _reason(chosen: list[Department], labels: dict[str, list[tuple[int, str]]],
            child: bool, emergency: bool) -> str:
    """추천 이유 문장. 1순위 진료과의 증상을 먼저, 점수 높은 순으로 최대 3개."""
    top = chosen[0]
    ordered = sorted(labels.get(top.name, []), key=lambda x: -x[0])
    for d in chosen[1:]:
        ordered += sorted(labels.get(d.name, []), key=lambda x: -x[0])
    symptoms: list[str] = []
    for _, label in ordered:
        if label not in symptoms:
            symptoms.append(label)

    if symptoms:
        cause = f"{', '.join(symptoms[:3])} 증상이 있어"
    elif emergency:
        cause = "응급이 의심되는 증상이 있어"
    else:
        cause = "증상으로 보아"
    if child:
        cause = f"어린이 환자이고 {cause}" if symptoms else "어린이 환자이므로"

    parts = []
    if emergency:
        parts.append(EMERGENCY_NOTICE)
    parts.append(f"{cause} {top.name} 진료를 추천합니다.")
    if len(chosen) > 1:
        parts.append(f"{', '.join(d.name for d in chosen[1:])} 진료도 고려해 보세요.")
    parts.append(_DISCLAIMER)
    return " ".join(parts)
