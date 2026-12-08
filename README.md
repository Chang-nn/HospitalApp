# AI 기반 병원 진료 예약 앱

목포대학교 소프트웨어공학 팀 프로젝트. **Android 앱(Java) + Flask 서버(Python 3.11) + MySQL 8**.

사용자가 증상을 입력하면 진료과를 추천받고, 의료진의 예약 가능 시간을 조회해 예약·변경·취소한다. 의료진은 자기 진료 일정을 등록한다.

## 기능과 담당
| 번호 | 기능 | 담당 | 브랜치 |
|---|---|---|---|
| ① | 회원 관리 (가입·로그인·탈퇴) | 고영창 | `feature/member` |
| ② | AI 증상 분석 | 고영창 | `feature/symptom` |
| ③ | 의료진 일정 조회 | 최비아 | `feature/schedule-view`, `feature/schedule-view-polish` |
| ④ | 예약 관리 | 이동은 | `feature/reservation-server`, `feature/reservation-app` |
| ⑤ | 의료진 일정 입력 | 박세진 | `feature/schedule-input` |
| 공통 | 서버 뼈대·인증·DB·공통 스타일 | 고영창 | `feature/common-style` 등 |

> ② "AI 증상 분석"은 서버 안의 규칙 기반 분류기(키워드 점수·부정 표현·소아·응급 표현)로 동작한다.
> 외부 AI API로 바꿀 수 있도록 `server/services/ai_service.py`의 `ExternalAiService`로 분리해 두었다.

## 문서
- [공통 계약 v2.2](docs/00_공통_계약_v2.md) — 이름·경로·JSON·테이블 약속 (**모든 팀원 필독**)
- [개발 계획 v2](docs/개발계획_v2.md) — 분담, Git 규칙, 일정
- [작업지시서](docs/작업지시서/) — [시작 안내(전원)](docs/작업지시서/00_시작안내_전원.md), 기능별 지시서
- 기능별 개발·테스트 결과서: [④ 예약 관리](docs/Reservation_Development.md), [⑤ 의료진 일정 입력](docs/ScheduleInput_Development.md)
- [시험 계정](docs/시험계정.md)

## 폴더
```
db/                     schema.sql, seed.sql, init_db.py (시험 데이터 생성)
server/                 Flask 서버 (app.py 실행)
server/tests/           서버 시험 (pytest)
android/                Android Studio 프로젝트 (패키지 com.mnu.hospital)
android/app/src/test/   앱 단위 시험 (JUnit 4)
docs/                   계약, 계획, 작업지시서, 기능별 결과서
```

## 빠른 실행
**저장소 경로에 한글·공백이 없어야 한다** (예: `C:\dev\HospitalApp`).

1. MySQL에 DB 만들기
   ```sql
   CREATE DATABASE hospital      DEFAULT CHARACTER SET utf8mb4;
   CREATE DATABASE hospital_test DEFAULT CHARACTER SET utf8mb4;
   ```
2. 서버 준비
   ```powershell
   cd server
   py -3.11 -m venv .venv
   .\.venv\Scripts\Activate.ps1
   pip install -r requirements.txt
   copy .env.example .env      # .env를 열어 DB 비밀번호 입력 (커밋 금지)
   python ..\db\init_db.py --reset
   python app.py               # http://localhost:5000/api
   ```
3. 앱: Android Studio에서 `android` 폴더 열기 → 에뮬레이터 실행 (서버 주소 `http://10.0.2.2:5000/api/`)
   - 실제 폰: 사용자 폴더의 `.gradle/gradle.properties`에 `SERVER_URL=http://<PC IP>:5000/api/` (같은 Wi-Fi, 방화벽 5000 허용)

## 시험
| 종류 | 위치 | 실행 | 내용 |
|---|---|---|---|
| 서버 (pytest) | `server/tests/` | `server` 폴더에서 `python -m pytest -q` | API 17개의 정상·오류·권한·경계값·DB 반영 (시험 DB `hospital_test`를 매 시험마다 새로 만든다) |
| 앱 (JUnit 4) | `android/app/src/test/java/` | Android Studio에서 `test` 폴더 우클릭 → **Run 'Tests in ...'** | 입력 검사(Validator), 날짜 표시, 오류 응답 읽기, Retrofit 요청 주소·JSON |

앱 단위 시험은 화면(Activity)과 떨어진 클래스만 시험한다. 그래서 입력 검사 규칙은 `MemberValidator`, `SymptomValidator`, `ScheduleValidator`처럼 별도 클래스로 둔다.

## 소스 문서화
- 모든 소스 파일 첫 줄: `담당: 이름 기능번호 | 설명`
- Java: 클래스·주요 메서드에 Javadoc(`/** ... */`). Android Studio **Tools → Generate JavaDoc**으로 HTML 문서를 만들 수 있다.
- Python: 모듈·클래스·함수에 docstring(`"""..."""`).

## 버전 관리 (요약)
- Git 작업은 전원 **GitHub Desktop**으로 한다 → [시작 안내](docs/작업지시서/00_시작안내_전원.md) 6·7장
- `main`에 직접 커밋하지 않는다 → 본인 브랜치 → Pull Request → 팀장 검토 후 병합
- 이미 병합된 브랜치에는 이어서 커밋하지 않는다 → main을 Pull한 뒤 새 브랜치에서 작업
- 커밋 메시지: `[기능번호] 무엇을 했는지` (예: `[④] 예약 취소 API 추가`)
- 한 파일은 한 사람만 수정한다. 공통 파일 변경은 팀장에게 요청
- `.env`, 비밀번호, API 키, 빌드 산출물은 커밋하지 않는다
