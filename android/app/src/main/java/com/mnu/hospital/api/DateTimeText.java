// 담당: 고영창 (공통) | 날짜시간 표시 (공통 계약 6·13장)
// 서버: "2026-12-10T09:00:00", "2026-12-10" → 화면: "12/10 09:00", "12/10 (목)"
package com.mnu.hospital.api;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** 서버 날짜시간 문자열을 화면 표시용으로 바꾸고, 화면 값을 서버 형식으로 바꾼다. 읽을 수 없는 값은 원문을 그대로 돌려준다. */
public final class DateTimeText {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MM/dd HH:mm");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd (E)", Locale.KOREAN);
    private static final DateTimeFormatter SERVER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private DateTimeText() {
    }

    /**
     * "2026-12-10T09:00:00" → "12/10 09:00"
     *
     * @param iso 서버 날짜시간
     * @return 월/일 시:분 (읽을 수 없으면 원문)
     */
    public static String dateTime(String iso) {
        try {
            return LocalDateTime.parse(iso).format(DATE_TIME);
        } catch (DateTimeParseException | NullPointerException e) {
            return String.valueOf(iso);
        }
    }

    /**
     * "2026-12-10T09:00:00" → "09:00"
     *
     * @param iso 서버 날짜시간
     * @return 시:분 (읽을 수 없으면 원문)
     */
    public static String time(String iso) {
        try {
            return LocalDateTime.parse(iso).format(TIME);
        } catch (DateTimeParseException | NullPointerException e) {
            return String.valueOf(iso);
        }
    }

    /**
     * "2026-12-10" → "12/10 (목)"
     *
     * @param isoDate 서버 날짜
     * @return 월/일 (요일) (읽을 수 없으면 원문)
     */
    public static String date(String isoDate) {
        try {
            return LocalDate.parse(isoDate).format(DATE);
        } catch (DateTimeParseException | NullPointerException e) {
            return String.valueOf(isoDate);
        }
    }

    /**
     * 서버로 보낼 형식: LocalDateTime → "2026-12-10T09:00:00"
     *
     * @param value 보낼 시각 (초 아래는 버린다)
     * @return 서버 날짜시간 문자열
     */
    public static String toServer(LocalDateTime value) {
        return value.withNano(0).format(SERVER);
    }
}
