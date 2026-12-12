# 예약 관리 개발 및 테스트 기록

HospitalApp의 ④ 예약 관리 기능을 설명한다. 담당자는 이동은이며, API 기준은 [공통 계약 v2.3의 9장 ④](00_공통_계약_v2.md)와 [예약 관리 작업지시서](작업지시서/04_이동은_예약관리.md)다.

## 소스 코드 구조

| 구성 요소 | 역할 |
|---|---|
| [ReservationView](../android/app/src/main/java/com/mnu/hospital/ui/reservation/ReservationView.java) | 일정 조회에서 받은 `slotId`로 예약 신청을 열고, 내 예약 목록·상세·변경·취소를 처리한다. |
| [ReservationApi](../android/app/src/main/java/com/mnu/hospital/api/ReservationApi.java) · [ReservationDto](../android/app/src/main/java/com/mnu/hospital/api/dto/ReservationDto.java) | Retrofit 요청 6개와 Gson이 읽고 쓰는 JSON 필드를 정의한다. |
| [ReservationController](../server/controllers/reservation.py) · [서버 DTO](../server/dto/reservation.py) | JWT에서 회원을 식별하고 소유권, 필수 항목, 시각 형식을 검증한다. API 응답을 계약의 JSON 형태로 변환한다. |
| [ReservationDao](../server/dao/reservation_dao.py) | MySQL에서 예약과 시간대를 조회한다. 예약 확정·변경·취소 때 관련 행을 잠그고 상태를 한 트랜잭션에서 변경한다. |

사용자가 화면에서 확인한 시작·종료 시각은 확정·변경 요청의 JSON 본문에 들어간다. 서버는 시간대를 잠근 뒤 두 시각을 다시 비교한다. 어느 하나라도 바뀌면 `409 SLOT_UNAVAILABLE`을 반환한다. 같은 시간대에 동시 예약이 들어오면 시간대 행 잠금과 DB의 `active_slot` 고유 제약이 확정 예약을 한 건으로 제한한다. 취소한 예약은 내 예약 목록에 남고 시간대는 다시 예약 가능해진다.

## 테스트

| 도구 | 검증 범위 |
|---|---|
| [JUnit 4](../android/app/src/test/java/com/mnu/hospital/api/ReservationApiTest.java) | HTTP 메서드·경로 6개, 확정·변경의 JSON 본문, 예약 가능 여부와 목록·변경 후보·취소 응답 매핑을 검사한다. 로컬 JVM에서 실행한다. |
| [pytest와 MySQL](../server/tests/test_reservation.py) | 인증·소유권, 동시 예약, 예약 변경·취소 시 시간대 상태, 확인 후 시각 변경 거절을 검사한다. |

Android Studio에서 `android` 폴더를 열고 `ReservationApiTest`를 실행한다. Gradle 8.7을 명령줄에서 사용할 수 있다면 `android` 폴더에서 다음 명령을 실행한다.

```powershell
gradle :app:testDebugUnitTest --tests com.mnu.hospital.api.ReservationApiTest
```

전체 Android 단위 테스트는 `gradle :app:testDebugUnitTest`로 실행한다. 서버는 [README의 시험 DB 설정](../README.md)에 따라 `hospital_test`를 준비한 뒤 `server` 폴더에서 `python -m pytest -q`를 실행한다.

## 검증 결과

- Android 디버그 빌드 성공. JUnit 50개가 통과했으며 새 예약 테스트 10개를 포함한다.
- Python 3.11.9와 격리된 MySQL에서 서버 pytest 174개 통과.

## 버전 관리

| 변경 범위 | 브랜치와 검토 위치 |
|---|---|
| Flask API, DAO, 서버 DTO와 서버 시험 | `feature/reservation-server` · [서버 PR #6](https://github.com/Chang-nn/HospitalApp/pull/6) |
| Android 화면·Retrofit, JUnit, 개발 기록 | `feature/reservation-app` · [Android PR #7](https://github.com/Chang-nn/HospitalApp/pull/7) |

GitHub Desktop에서 변경 파일을 확인하고 `[④]`로 시작하는 커밋 메시지를 사용한다. 서버와 Android 변경을 각각 담당 브랜치에 커밋한다.

## 이후 반영 (2026-12-08, 공통 화면 개선)

- 확인창·토스트를 공통 부품 `ConfirmSheet`·`SelectSheet`·`Notice`로 바꿨다.
- 예약을 확정하면 "예약 완료" 상세를 보여 주고, 내 예약이 없으면 [예약하러 가기] 버튼으로 일정 조회로 이동한다.
- ③ 일정 조회에서 시간을 고르면 확인 시트를 거쳐 예약 화면으로 넘어온다.
- 최신 `main` 기준: 서버 pytest 174개, Android JUnit 65개 모두 통과.

## 이후 반영 (2026-12-12, 화면 세부 수정)

- 내 예약 목록을 **예정된 예약**(확정이고 아직 시작 전, 가까운 순)과 **지난·취소된 예약**으로 나눠 구역 제목과 개수를 보여 준다.
- 빈 목록에서 [예약하러 가기]로 이동하면 빈 목록 화면은 닫아, 예약 뒤 돌아왔을 때 빈 화면이 남지 않게 했다.
- 화면 문구를 앱 전체 말투("~해요")에 맞췄다.
