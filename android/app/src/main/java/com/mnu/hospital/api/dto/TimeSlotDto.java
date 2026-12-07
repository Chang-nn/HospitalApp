// 담당: 고영창 (공통) | TimeSlotDto (공통 계약 8장). 날짜시간은 "2026-12-10T09:00:00" 문자열.
package com.mnu.hospital.api.dto;

public class TimeSlotDto {
    public Long slotId;
    public Long doctorId;
    public String startAt;
    public String endAt;
    public SlotStatus status;
}
