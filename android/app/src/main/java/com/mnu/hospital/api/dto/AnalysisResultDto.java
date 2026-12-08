// 담당: 고영창 ② | AnalysisResultDto (공통 계약 8장)
package com.mnu.hospital.api.dto;

import java.util.List;

/** 증상 분석 응답 */
public class AnalysisResultDto {
    /** 분석 결과 상태 */
    public AnalysisStatus status;
    /** 추천 진료과 (최대 3개, 실패면 빈 목록) */
    public List<DepartmentDto> departments;
    /** 추천 이유 또는 실패 안내 문구 */
    public String reason;
    /** 응급 표현이 있으면 true — 화면에서 119 안내를 보여 준다 */
    public Boolean emergency;
}
