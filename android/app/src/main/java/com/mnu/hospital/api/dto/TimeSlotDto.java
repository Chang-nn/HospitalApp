// 담당: 고영창 (공통) | TimeSlotDto (공통 계약 8장). 날짜시간은 "2026-12-10T09:00:00" 문자열.
package com.mnu.hospital.api.dto;

/** 의료진 진료 시간대 */
public class TimeSlotDto {
    /** 시간대 번호 (일정 추가 요청에서는 null) */
    public Long slotId;
    /** 의료진 번호 */
    public Long doctorId;
    /** 시작 시각 "2026-12-10T09:00:00" */
    public String startAt;
    /** 종료 시각 "2026-12-10T09:30:00" */
    public String endAt;
    /** 예약 가능 여부 */
    public SlotStatus status;
}
