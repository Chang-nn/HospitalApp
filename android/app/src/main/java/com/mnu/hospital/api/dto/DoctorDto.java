// 담당: 고영창 (공통) | DoctorDto (공통 계약 8장)
package com.mnu.hospital.api.dto;

/** 의료진 */
public class DoctorDto {
    /** 의료진 번호 */
    public Long doctorId;
    /** 의료진 이름 */
    public String name;
    /** 소속 진료과 번호 */
    public Long departmentId;
    /** 소속 진료과 이름 */
    public String departmentName;
}
