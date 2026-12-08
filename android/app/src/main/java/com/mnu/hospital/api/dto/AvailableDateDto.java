// 담당: 최비아 ③ | 예약 가능 날짜와 남은 시간대 수 (GET /doctors/{id}/available-dates?withCount=true)
package com.mnu.hospital.api.dto;

/** 예약 가능 날짜 하나와 그날 남은 시간대 수 */
public class AvailableDateDto {
    /** 날짜 (YYYY-MM-DD) */
    public String date;
    /** 그날 예약 가능한 시간대 수 */
    public int availableCount;
}
