// 담당: 고영창 ① | LoginResultDto (공통 계약 8장). doctorId 는 의료진만, 그 외 null.
package com.mnu.hospital.api.dto;

/** 로그인 응답 */
public class LoginResultDto {
    /** 회원 번호 */
    public Long memberId;
    /** 역할 */
    public MemberRole role;
    /** 의료진 번호 (의료진만, 그 외 null) */
    public Long doctorId;
    /** JWT — 이후 요청의 Authorization 헤더에 쓴다 */
    public String token;
}
