// 담당: 고영창 ② | AnalysisResultDto (공통 계약 8장)
package com.mnu.hospital.api.dto;

import java.util.List;

public class AnalysisResultDto {
    public AnalysisStatus status;
    public List<DepartmentDto> departments;
    public String reason;
    public Boolean emergency;
}
