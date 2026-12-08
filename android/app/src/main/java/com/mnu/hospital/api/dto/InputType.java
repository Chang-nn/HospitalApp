// 담당: 고영창 (공통) | 열거형 (공통 계약 7장) — 증상 입력 방식
package com.mnu.hospital.api.dto;

/** 증상 입력 방식 */
public enum InputType {
    /** 글로 입력 */
    TEXT,
    /** 음성 인식으로 입력 (사용자가 확인·수정한 뒤 보낸다) */
    VOICE
}
