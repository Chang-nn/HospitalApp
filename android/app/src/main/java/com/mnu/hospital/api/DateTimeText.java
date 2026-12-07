// 담당: 고영창 (공통) | 날짜시간 표시 (공통 계약 6·13장)
// 서버: "2026-12-10T09:00:00", "2026-12-10" → 화면: "12/10 09:00", "12/10 (목)"
package com.mnu.hospital.api;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class DateTimeText {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MM/dd HH:mm");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd (E)", Locale.KOREAN);
    private static final DateTimeFormatter SERVER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private DateTimeText() {
    }

    /** "2026-12-10T09:00:00" → "12/10 09:00" */
    public static String dateTime(String iso) {
        try {
            return LocalDateTime.parse(iso).format(DATE_TIME);
        } catch (DateTimeParseException | NullPointerException e) {
            return String.valueOf(iso);
        }
    }

    /** "2026-12-10T09:00:00" → "09:00" */
    public static String time(String iso) {
        try {
            return LocalDateTime.parse(iso).format(TIME);
        } catch (DateTimeParseException | NullPointerException e) {
            return String.valueOf(iso);
        }
    }

    /** "2026-12-10" → "12/10 (목)" */
    public static String date(String isoDate) {
        try {
            return LocalDate.parse(isoDate).format(DATE);
        } catch (DateTimeParseException | NullPointerException e) {
            return String.valueOf(isoDate);
        }
    }

    /** 서버로 보낼 형식: LocalDateTime → "2026-12-10T09:00:00" */
    public static String toServer(LocalDateTime value) {
        return value.withNano(0).format(SERVER);
    }
}
