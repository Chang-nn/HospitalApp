"""담당: 고영창 ② | 증상 분석 서비스 (ExternalAiService) — 빈 자리

규칙 기반(키워드 점수)으로 진료과를 고르고 응급 표현을 감지한다. 외부 AI API는 이후 선택.
증상 문장과 분석 결과는 저장하지 않고 로그에도 남기지 않는다.
"""


class ExternalAiService:
    @staticmethod
    def analyze_symptom(text: str):
        raise NotImplementedError
