// 담당: 고영창 (공통) | 열거형 (공통 계약 7장) — 일정 작업 종류
package com.mnu.hospital.api.dto;

/** 의료진 일정 입력 작업 종류 */
public enum ScheduleAction {
    /** 시간대 추가 */
    CREATE,
    /** 시간대 시각 수정 */
    UPDATE,
    /** 시간대 삭제 (예약 기록이 있으면 불가) */
    DELETE
}
