// 담당: 고영창 (공통) | 열거형 (공통 계약 7장) — 사용자·의료진·관리자
package com.mnu.hospital.api.dto;

/** 회원 역할 */
public enum MemberRole {
    /** 일반 사용자(환자) */
    USER,
    /** 의료진 — 자기 일정을 입력할 수 있다 */
    DOCTOR,
    /** 관리자 — 모든 의료진 일정을 입력할 수 있다 */
    ADMIN
}
