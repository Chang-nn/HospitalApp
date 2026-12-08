// 담당: 고영창 ② | 증상 분석 API (공통 계약 9장 ②)
// 분석 실패·시간 초과도 200 으로 오고 status(FAILED·TIMEOUT)로 구분한다.
package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.AnalysisResultDto;
import com.mnu.hospital.api.dto.SymptomInputDto;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface SymptomApi {
    @POST("symptoms/analyze")
    Call<AnalysisResultDto> analyze(@Body SymptomInputDto body);
}
