// 담당: 고영창 (공통) | 열거형 (공통 계약 7장) — 분석 성공·실패·시간 초과
package com.mnu.hospital.api.dto;

/** 증상 분석 결과 상태 */
public enum AnalysisStatus {
    /** 추천 진료과가 있음 */
    SUCCESS,
    /** 알맞은 진료과를 찾지 못함 */
    FAILED,
    /** 5초 안에 분석이 끝나지 않음 */
    TIMEOUT
}
