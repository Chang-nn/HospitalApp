# 의료진 일정 입력 기능 개발 및 테스트 결과서

- 프로젝트: HospitalApp
- 담당 기능: ⑤ 의료진 일정 입력
- 담당자: 박세진
- 작성일: 2026.12.08

## 1. 개발 목적

의료진이 자신의 진료 가능 일정을 조회, 등록, 수정 및 삭제할 수 있도록 구현한다. 관리자는 의료진 번호를 기준으로 관리 대상을 선택할 수 있으며, 일반 사용자의 일정 관리 접근은 제한한다. 시간 중복 및 예약 기록이 있는 일정의 변경을 방지하여 진료 일정의 일관성을 유지한다.

## 2. 개발 환경

| 구분 | 기술 및 환경 |
|---|---|
| 클라이언트 | Android Studio, Java 17, minSdk 26, targetSdk 34 |
| 화면 구성 | XML, Material Components, LinearLayout, ScrollView |
| API 통신 | Retrofit 2.11.0, Gson, OkHttp 4.12.0 |
| 서버 | Python, Flask, JWT 인증 |
| 데이터베이스 | MySQL, PyMySQL |
| 테스트 | pytest, JUnit 4.13.2 |
| 버전 관리 | Git, GitHub |

## 3. 주요 기능 및 처리 구조

| 기능 | 처리 내용 |
|---|---|
| 일정 조회 | 해당 의료진의 오늘 자정 이후 시작 일정을 시간순으로 조회 |
| 일정 등록 | 시작 및 종료 시간 입력 후 유효성 검사 및 저장 |
| 일정 수정 | 기존 일정 번호를 유지하여 시작·종료 시간 변경 |
| 일정 삭제 | 예약 기록이 없고 보호 조건에 해당하지 않는 일정 삭제 |
| 입력 검사 | 필수값, 시간 순서, 동일 날짜, 최대 4시간, 미래 시간 검사 |
| 권한 검사 | 의료진 본인 일정, 관리자 대상 의료진 일정 관리, 일반 사용자 차단 |
| 중복 방지 | 동일 의료진의 겹치는 일정 차단, 인접 일정 허용 |
| 예약 보호 | BOOKED 상태 또는 취소된 예약을 포함한 예약 기록이 있는 일정 변경 차단 |

처리 흐름: Android 화면 → ScheduleValidator(등록·수정 입력 검사) → Retrofit API → Flask Controller(인증·권한·입력 검사) → DAO(충돌 재검사 및 DB 처리) → MySQL → JSON 응답 → 화면 갱신.

클라이언트 검사는 사용자 편의를 위한 것이며 서버의 권한 및 입력 검사를 대체하지 않는다. DAO는 동일 의료진 행 잠금과 변경 직전 충돌 재검사를 적용한다. 화면에서는 BOOKED 상태의 수정·삭제 버튼을 숨기며, 예약 이력이 있는 일정의 최종 보호는 서버에서 수행한다.

## 4. 소스 코드 문서화

| 파일 | 역할 | 문서화 방식 |
|---|---|---|
| `ScheduleInputView.java` | 화면 초기화, 입력, 조회 및 일정 변경 | JavaDoc, 기능별 주석 |
| `ScheduleValidator.java` | 날짜·시간 유효성 검사 | JavaDoc, 매개변수·반환값 설명 |
| `ScheduleManageApi.java` | Retrofit API 인터페이스 및 요청·응답 모델 | JavaDoc |
| `ScheduleValidatorTest.java` | 일정 검증 로직 단위 테스트 | JavaDoc, 테스트별 주석 |
| `server/controllers/schedule_manage.py` | 인증 후 권한·입력 검사 및 요청 처리 | Docstring, Args/Returns/Raises |
| `server/dao/schedule_manage_dao.py` | SQL 조회·변경, 충돌 검사, 트랜잭션 | Docstring, SQL 설명 |
| `server/tests/test_schedule_manage.py` | 서버 API 및 DB 반영 테스트 | Docstring, 테스트별 설명 |

Java 소스 패키지는 `com.mnu.hospital.ui.scheduleinput` 및 `com.mnu.hospital.api`이며, JUnit 테스트는 `android/app/src/test/java/com/mnu/hospital/ui/scheduleinput/`에 위치한다.

## 5. API 명세

| HTTP | 경로 | 설명 |
|---|---|---|
| GET | `/api/doctors/{doctorId}/slots` | 일정 목록 조회 |
| POST | `/api/doctors/{doctorId}/slots` | 일정 등록·수정·삭제 |

POST 등록 예시(설명용 날짜):

```json
{
  "action": "CREATE",
  "slot": {
    "startAt": "2027-01-14T10:00:00",
    "endAt": "2027-01-14T10:30:00"
  }
}
```

수정은 `action`을 `UPDATE`로 지정하고 `slotId`를 포함한다. 삭제는 `action`을 `DELETE`로 지정하고 `slotId`를 전달한다. 성공 응답은 `{"success": true}`이다.

| HTTP 상태 | 의미 |
|---|---|
| 200 | 요청 성공 |
| 400 | 잘못된 입력 |
| 401 | 인증 필요 |
| 403 | 권한 없음 |
| 404 | 의료진 또는 일정 없음 |
| 409 | 시간 중복 또는 예약 기록 충돌 |

## 6. JUnit 단위 테스트

### 6.1 설정 및 실행 방법

앱 모듈 `build.gradle`의 `dependencies`에 다음을 추가한다.

```gradle
testImplementation 'junit:junit:4.13.2'
```

Android Studio Gradle 창에서 `:app:testDebugUnitTest`를 실행한다. 현재 작업 환경에서는 Gradle Wrapper 실행 파일이 확인되지 않아 IDE를 이용하였다.

`ScheduleValidator`는 화면 및 서버와 독립적으로 검증할 수 있도록 분리하였으며, 기준 시간을 인자로 전달하여 반복 가능한 테스트를 구성하였다.

### 6.2 테스트 결과

2026.12.08 확인한 JUnit HTML 보고서 기준: 총 11개, 실패 0개, 건너뜀 0개, 성공률 100%.

| ID | 테스트 메서드 | 기대 결과 | 확인 결과 |
|---|---|---|---|
| TC01 | testValidSchedule | VALID | 통과 |
| TC02 | testSameStartAndEnd | INVALID_ORDER | 통과 |
| TC03 | testReversedTime | INVALID_ORDER | 통과 |
| TC04 | testExactlyFourHours | VALID | 통과 |
| TC05 | testOverFourHours | INVALID_DURATION | 통과 |
| TC06 | testPastSchedule | PAST_TIME | 통과 |
| TC07 | testCurrentTime | PAST_TIME | 통과 |
| TC08 | testMissingDateTime | MISSING_INPUT | 통과 |
| TC09 | testMissingStartTime | MISSING_INPUT | 통과 |
| TC10 | testMissingEndTime | MISSING_INPUT | 통과 |
| TC11 | testDifferentDate | DIFFERENT_DATE | 통과 |

보고서 경로: `android/app/build/reports/tests/testDebugUnitTest/index.html`

JUnit의 검증 범위는 일정 입력 유효성 검사이며 화면, API 및 데이터베이스 전체의 동작을 검증하는 것은 아니다.

## 7. 서버 및 수동 테스트

### 7.1 pytest

담당 기능 테스트에서 45개 통과가 확인되었다(문서화 전 실행 결과). 테스트 범위는 인증 및 접근 권한, 존재하지 않는 의료진과 일정, 입력 오류, 등록·수정·삭제, 중복 및 인접 일정, 예약 보호 및 DB 반영이다.

서버의 테스트 전용 DB 설정을 확인한 후 서버 디렉터리에서 실행한다.

```powershell
python -m pytest tests/test_schedule_manage.py -q
```

전체 서버 테스트는 `python -m pytest -q`로 실행할 수 있다. 최종 문서화 이후 재실행 및 전체 통합 테스트 결과는 아직 확인되지 않았다.

### 7.2 수동 테스트 결과

| 시험 항목 | 확인 결과 |
|---|---|
| 의료진 로그인 및 일정 화면 진입 | 정상 |
| 전체 일정 조회 및 스크롤 | 정상 |
| 일정 추가 및 DB 저장 | 정상 |
| 일정 수정 및 기존 번호 유지 | 정상 |
| 일정 삭제 및 DB 반영 | 정상 |
| 중복 시간 등록 방지 | 정상 |
| 시작·종료 시간 역전 방지 | 정상 |
| 검증 클래스 연결 후 앱 재실행 | 정상 화면 표시 확인 |
| 검증 클래스 연결 후 전체 기능 재시험 | 미완료 |
| 예약 완료 화면의 수정·삭제 버튼 제한 | 성공: 예약 완료 상태 표시, 수정·삭제 버튼 숨김 및 보호 안내 문구 확인 |
| 관리자 계정 화면 시험 | 보류(서버 권한 자동 테스트와 별도) |

예약 보호와 관리자 권한은 서버 자동 테스트 범위에 포함되지만, 안드로이드 화면 수동 시험까지 완료된 것으로 간주하지 않는다.

## 8. 오류 해결 및 개선 과정

| 문제 | 해결 내용 |
|---|---|
| 일정 목록 일부만 표시됨 | ScrollView 내부 목록을 LinearLayout으로 변경하고 동적 항목 표시 적용 |
| 일정 수정 시 시간 충돌 | 겹치지 않는 시간으로 변경하여 기존 일정 번호 유지 확인 |
| JUnit 코드 인식 오류 | 테스트 소스 위치를 src/test/java로 정리하고 Gradle 설정 및 IDE 캐시 초기화 |
| Gradle Wrapper 실행 파일 부재 | Android Studio Gradle 작업으로 단위 테스트 실행 |

## 9. 버전 관리

- 저장소: `Chang-nn/HospitalApp`
- 작업 브랜치: `feature/schedule-input`
- 통합 대상: `main`
- 서버 담당 기능의 Commit 및 Push는 수행됨.
- 서버 PR 병합 여부, 최신 문서화 변경 사항의 Commit/Push 및 Android PR은 확인 예정.
- 공통 `app/build.gradle` 변경은 팀원과 공유하고 충돌 여부를 확인한다.

최종 변경 사항 확인 명령:

```powershell
git status
git branch --show-current
git diff --stat
git diff --check
```

검토 후 담당 파일만 스테이징하고 커밋한다. `.env`, `local.properties`, 빌드 산출물, IDE 캐시 등 로컬 설정과 민감 정보는 커밋하지 않는다. 실제 커밋 해시와 PR 번호는 최종 제출 시 기록한다.

## 10. 결론 및 남은 확인 사항

의료진 일정 관리 기능을 구현하고 주요 CRUD 동작과 DB 반영을 확인하였다. 서버 pytest 45개 및 Java JUnit 11개 통과 결과를 확보하였다. JavaDoc과 Python Docstring을 활용하여 소스 코드의 역할 및 검증 조건을 문서화하였다.

최종 제출 전에는 문서화 이후 재시험, 예약 보호 및 관리자 화면 시험, 검증 클래스 연결 이후 주요 기능 재시험, Git 변경 파일 검토와 PR 병합 여부를 확인해야 한다. 테스트 예약 생성 오류 이후 열린 트랜잭션이 있다면 롤백하고 개발용 DB 상태도 확인한다.

## 최종 재시험 결과

- 시험 일자: 2026.12.08
- Python 전체 테스트: 150개 통과, 실패 0개
- Python 테스트 실행 시간: 83.28초
- JUnit 최초 테스트: 11개 통과, 실패 0개
- JUnit 최초 테스트 성공률: 100%
- JUnit 최종 재시험: BUILD SUCCESSFUL
- JUnit 최종 빌드 시간: 18초

소스 코드 문서화 이후 서버 전체 테스트 및
안드로이드 단위 테스트를 재실행하여
정상적으로 완료되는 것을 확인하였다.

## 최종 통합 테스트 결과

- 시험 일자: 2026.12.08
- 통합 시험 기준 Commit: df5abb0
- Python pytest: 160개 통과
- Python 테스트 실행 시간: 94.39초
- Java JUnit: 51개 통과
- JUnit 테스트 실행 시간: 0.969초
- 전체 자동화 테스트: 211개
- 실패 및 제외된 테스트: 0개
- 전체 테스트 성공률: 100%

### JUnit 세부 시험 결과

| 시험 대상 | 시험 개수 | 실패 | 성공률 |
|---|---:|---:|---:|
| 공통 API | 18 | 0 | 100% |
| 회원 관리 | 12 | 0 | 100% |
| 의료진 일정 입력 | 11 | 0 | 100% |
| 증상 입력 | 10 | 0 | 100% |
| 합계 | 51 | 0 | 100% |

### 예약된 일정 보호 화면 시험

- 시험 대상: 2026.12.14 14:00~14:30 일정
- 예약 완료 상태 표시: 정상
- 수정 및 삭제 버튼 숨김: 정상
- 예약 보호 안내 문구 표시: 정상
- 최종 시험 결과: 성공

### 버전 관리 결과

- 작업 브랜치: feature/schedule-input
- 기능 구현 Commit: a8b3500
- Pull Request 제출 완료
- build.gradle 병합 충돌 해결 완료
- GitHub 및 로컬 코드 동기화 완료
- 최신 코드 반영 후 자동화 테스트 통과
- 통합 앱 실행 및 일정 조회 정상 확인
- 검토 후 `main`에 병합 완료

### 추가 확인 사항

- 예약 보호 화면 수동 시험 완료
- 관리자 권한 서버 자동 테스트 통과
- 관리자 화면 수동 시험은 추가 확인 필요
- main 브랜치 최종 병합 후 통합 검증 필요

### 이후 반영 (2026.12.08, 공통 화면 개선)

- 날짜·시각 입력을 앱 모양의 선택 시트(`SelectSheet`)로 바꿈: 날짜는 오늘부터 60일, 시작 08:00~20:00 30분 단위, 종료는 시작+30분~+4시간
- 삭제 확인을 확인 시트(`ConfirmSheet`, 빨간 버튼)로 바꿈
- 최신 `main` 기준 자동화 시험: 서버 pytest 174개, Android JUnit 65개 모두 통과

### 이후 반영 (2026.12.12, 화면 세부 수정)

- 관리자는 의료진 번호를 입력하는 대신 [의료진 선택]을 눌러 "진료과 · 이름" 목록에서 고른다 (③과 같은 `GET /departments`, `GET /departments/{id}/doctors` 사용)
- 삭제 확인 문구에 삭제할 일정 시간을 함께 보여 준다 (예: "12/14 09:00 ~ 09:30 진료 일정을 삭제할까요?")
- 화면 문구를 앱 전체 말투("~해요")에 맞춤
- 관리자 계정(admin01)으로 의료진 선택 → 일정 목록 조회를 에뮬레이터에서 확인
