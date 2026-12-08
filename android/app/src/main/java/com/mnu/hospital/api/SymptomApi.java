// 담당: 고영창 ② | 증상 분석 API (공통 계약 9장 ②)
// 분석 실패·시간 초과도 200 으로 오고 status(FAILED·TIMEOUT)로 구분한다.
package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.AnalysisResultDto;
import com.mnu.hospital.api.dto.SymptomInputDto;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

/** 증상 분석 API (공통 계약 9장 ②). */
public interface SymptomApi {
    /**
     * 증상 문장을 보내 추천 진료과를 받는다. 실패·시간 초과도 200 이며 status 로 구분한다.
     *
     * @param body 입력 방식(TEXT·VOICE)과 다듬은 증상 문장
     * @return 분석 결과 (진료과 최대 3개, 이유, 응급 여부)
     */
    @POST("symptoms/analyze")
    Call<AnalysisResultDto> analyze(@Body SymptomInputDto body);
}
