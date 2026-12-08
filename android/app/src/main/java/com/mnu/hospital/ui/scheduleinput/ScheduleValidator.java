// 담당: 박세진 ⑤ | 의료진 일정 입력 유효성 검증
package com.mnu.hospital.ui.scheduleinput;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 의료진 진료 일정의 날짜 및 시간 유효성을 검사하는 클래스.
 *
 * <p>일정 등록 및 수정 요청을 서버로 전송하기 전에
 * 필수 입력값, 시간 순서, 날짜 일치 여부,
 * 최대 진료 시간 및 과거 일정 여부를 검사한다.</p>
 *
 * <p>안드로이드 화면과 독립적으로 구현하여
 * JUnit 단위 테스트를 수행할 수 있도록 한다.</p>
 *
 * @author 박세진
 */
public final class ScheduleValidator {

    /** 최대 허용 진료 시간 */
    private static final long MAX_HOURS = 4;

    /** 일정 유효성 검사 결과 */
    public enum Result {
        VALID,
        MISSING_INPUT,
        INVALID_ORDER,
        DIFFERENT_DATE,
        INVALID_DURATION,
        PAST_TIME
    }

    /**
     * 객체 생성을 방지하는 생성자.
     */
    private ScheduleValidator() {
    }

    /**
     * 진료 일정의 유효성을 검사한다.
     *
     * @param start 시작 날짜 및 시간
     * @param end 종료 날짜 및 시간
     * @param now 검사 기준이 되는 현재 시간
     * @return 일정 유효성 검사 결과
     */
    public static Result validate(
            LocalDateTime start,
            LocalDateTime end,
            LocalDateTime now
    ) {

        // 1. 필수 입력값 검사
        if (start == null || end == null || now == null) {
            return Result.MISSING_INPUT;
        }

        // 2. 시작 및 종료 시간 순서 검사
        if (!start.isBefore(end)) {
            return Result.INVALID_ORDER;
        }

        // 3. 시작 날짜와 종료 날짜 일치 여부 검사
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            return Result.DIFFERENT_DATE;
        }

        // 4. 최대 진료 시간 검사
        if (Duration.between(start, end)
                .compareTo(Duration.ofHours(MAX_HOURS)) > 0) {

            return Result.INVALID_DURATION;
        }

        // 5. 과거 및 현재 시간 등록 방지
        if (!start.isAfter(now)) {
            return Result.PAST_TIME;
        }

        // 모든 검사 조건을 충족한 경우
        return Result.VALID;
    }
}