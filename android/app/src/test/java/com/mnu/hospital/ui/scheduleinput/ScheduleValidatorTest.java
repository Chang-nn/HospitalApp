// 담당: 박세진 ⑤ | 의료진 일정 입력 JUnit 단위 테스트
package com.mnu.hospital.ui.scheduleinput;

import org.junit.Test;
import java.time.LocalDateTime;

import static org.junit.Assert.assertEquals;

/**
 * 의료진 진료 일정 유효성 검증 단위 테스트.
 * 정상 입력 및 예외 상황을 검증한다.
 */
public class ScheduleValidatorTest {

    private static final LocalDateTime NOW =
            LocalDateTime.of(2026, 12, 8, 9, 0);

    private static final LocalDateTime START =
            LocalDateTime.of(2026, 12, 14, 10, 0);

    /** TC01. 정상적인 진료 일정 */
    @Test
    public void testValidSchedule() {
        assertEquals(
                ScheduleValidator.Result.VALID,
                ScheduleValidator.validate(
                        START, START.plusMinutes(30), NOW)
        );
    }

    /** TC02. 시작 시간과 종료 시간 동일 */
    @Test
    public void testSameStartAndEnd() {
        assertEquals(
                ScheduleValidator.Result.INVALID_ORDER,
                ScheduleValidator.validate(
                        START, START, NOW)
        );
    }

    /** TC03. 시작 시간과 종료 시간 역전 */
    @Test
    public void testReversedTime() {
        assertEquals(
                ScheduleValidator.Result.INVALID_ORDER,
                ScheduleValidator.validate(
                        START, START.minusHours(1), NOW)
        );
    }

    /** TC04. 정확히 4시간 입력 */
    @Test
    public void testExactlyFourHours() {
        assertEquals(
                ScheduleValidator.Result.VALID,
                ScheduleValidator.validate(
                        START, START.plusHours(4), NOW)
        );
    }

    /** TC05. 최대 허용 시간 4시간 초과 */
    @Test
    public void testOverFourHours() {
        assertEquals(
                ScheduleValidator.Result.INVALID_DURATION,
                ScheduleValidator.validate(
                        START,
                        START.plusHours(4).plusMinutes(1),
                        NOW)
        );
    }

    /** TC06. 과거 일정 입력 */
    @Test
    public void testPastSchedule() {
        assertEquals(
                ScheduleValidator.Result.PAST_TIME,
                ScheduleValidator.validate(
                        NOW.minusHours(1),
                        NOW.minusMinutes(30),
                        NOW)
        );
    }

    /** TC07. 현재 시간 입력 */
    @Test
    public void testCurrentTime() {
        assertEquals(
                ScheduleValidator.Result.PAST_TIME,
                ScheduleValidator.validate(
                        NOW, NOW.plusMinutes(30), NOW)
        );
    }

    /** TC08. 날짜 및 시간 정보 전체 누락 */
    @Test
    public void testMissingDateTime() {
        assertEquals(
                ScheduleValidator.Result.MISSING_INPUT,
                ScheduleValidator.validate(
                        null, null, NOW)
        );
    }

    /** TC09. 시작 시간 누락 */
    @Test
    public void testMissingStartTime() {
        assertEquals(
                ScheduleValidator.Result.MISSING_INPUT,
                ScheduleValidator.validate(
                        null, START.plusMinutes(30), NOW)
        );
    }

    /** TC10. 종료 시간 누락 */
    @Test
    public void testMissingEndTime() {
        assertEquals(
                ScheduleValidator.Result.MISSING_INPUT,
                ScheduleValidator.validate(
                        START, null, NOW)
        );
    }

    /** TC11. 서로 다른 날짜 입력 */
    @Test
    public void testDifferentDate() {

        LocalDateTime start =
                LocalDateTime.of(2026, 12, 14, 23, 30);

        LocalDateTime end =
                LocalDateTime.of(2026, 12, 15, 0, 30);

        assertEquals(
                ScheduleValidator.Result.DIFFERENT_DATE,
                ScheduleValidator.validate(start, end, NOW)
        );
    }
}