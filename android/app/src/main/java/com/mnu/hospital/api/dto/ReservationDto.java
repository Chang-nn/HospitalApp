// 담당: 이동은 ④
package com.mnu.hospital.api.dto;

/** 예약 확정·목록·변경 응답의 공통 DTO. 날짜시간은 초 단위 ISO 문자열로 받는다. */
public class ReservationDto {
    public Long reservationId;
    public Long slotId;
    public Long doctorId;
    public String doctorName;
    public String departmentName;
    public String startAt;
    public String endAt;
    public ReservationStatus status;
}
