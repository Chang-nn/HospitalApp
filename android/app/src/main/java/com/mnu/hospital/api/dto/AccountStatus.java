// 담당: 고영창 (공통) | 열거형 (공통 계약 7장) — 사용 중·탈퇴
package com.mnu.hospital.api.dto;

/** 회원 계정 상태 */
public enum AccountStatus {
    /** 사용 중 */
    ACTIVE,
    /** 탈퇴함 (로그인 불가) */
    WITHDRAWN
}
