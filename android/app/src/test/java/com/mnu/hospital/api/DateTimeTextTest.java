// 담당: 고영창 (공통) | DateTimeText 단위 테스트 (JUnit 4)
package com.mnu.hospital.api;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDateTime;

/** 서버 날짜시간 문자열 ↔ 화면 표시 변환 테스트 (공통 계약 6장 형식). */
public class DateTimeTextTest {

    @Test
    public void dateTime_서버형식을_월일_시분으로() {
        assertEquals("12/10 09:00", DateTimeText.dateTime("2026-12-10T09:00:00"));
    }

    @Test
    public void time_시분만() {
        assertEquals("14:30", DateTimeText.time("2026-12-10T14:30:00"));
    }

    @Test
    public void date_요일을_한글로() {
        // 2026-12-10 은 목요일
        assertEquals("12/10 (목)", DateTimeText.date("2026-12-10"));
    }

    @Test
    public void 한자리_월일시분은_앞에_0을_붙인다() {
        // ③ 일정 선택 화면에서 쓰는 형식 (최비아 테스트에서 가져옴)
        assertEquals("01/02 09:05", DateTimeText.dateTime("2026-01-02T09:05:00"));
        assertEquals("09:35", DateTimeText.time("2026-01-02T09:35:00"));
    }

    @Test
    public void 형식이_틀리거나_null이면_원문을_그대로_보여준다() {
        assertEquals("내일", DateTimeText.dateTime("내일"));
        assertEquals("null", DateTimeText.time(null));
        assertEquals("2026/12/10", DateTimeText.date("2026/12/10"));
    }

    @Test
    public void toServer_초까지만_보낸다() {
        LocalDateTime value = LocalDateTime.of(2026, 12, 10, 9, 0, 0, 123_000_000);
        assertEquals("2026-12-10T09:00:00", DateTimeText.toServer(value));
    }

    @Test
    public void toServer_결과를_다시_읽으면_같은_시각() {
        LocalDateTime value = LocalDateTime.of(2026, 1, 5, 17, 45, 30);
        assertEquals("01/05 17:45", DateTimeText.dateTime(DateTimeText.toServer(value)));
    }
}
