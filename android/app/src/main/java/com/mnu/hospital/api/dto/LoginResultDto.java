// 담당: 고영창 ① | LoginResultDto (공통 계약 8장). doctorId 는 의료진만, 그 외 null.
package com.mnu.hospital.api.dto;

public class LoginResultDto {
    public Long memberId;
    public MemberRole role;
    public Long doctorId;
    public String token;
}
