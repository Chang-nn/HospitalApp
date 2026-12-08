// 담당: 이동은 ④
package com.mnu.hospital.api.dto;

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
