// 담당: 박세진 ⑤ | 의료진 일정 입력 API

package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.DepartmentDto;
import com.mnu.hospital.api.dto.DoctorDto;
import com.mnu.hospital.api.dto.TimeSlotDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;

/**
 * 의료진 진료 일정 관리를 위한 REST API 인터페이스.
 *
 * Retrofit을 이용하여 안드로이드 애플리케이션과
 * Python Flask 서버 간의 데이터 통신을 수행한다.
 *
 * 의료진의 기존 진료 일정 조회와
 * 일정 등록, 수정, 삭제 요청을 처리한다.
 */
public interface ScheduleManageApi {

    /**
     * 관리자가 의료진을 목록에서 고를 수 있도록 진료과 전체를 조회한다 (공통 계약 9장 ③과 같은 API).
     *
     * @return 진료과 목록을 포함하는 API 호출 객체
     */
    @GET("departments")
    Call<List<DepartmentDto>> getDepartments();

    /**
     * 관리자가 의료진을 목록에서 고를 수 있도록 진료과의 의료진을 조회한다 (공통 계약 9장 ③과 같은 API).
     *
     * @param departmentId 진료과 고유 번호
     * @return 의료진 목록을 포함하는 API 호출 객체
     */
    @GET("departments/{departmentId}/doctors")
    Call<List<DoctorDto>> getDoctors(
            @Path("departmentId") long departmentId
    );

    /**
     * 지정된 의료진의 기존 진료 일정을 조회한다.
     *
     * @param doctorId 조회할 의료진의 고유 번호
     * @return 의료진의 진료 일정 목록을 포함하는 API 호출 객체
     */
    @GET("doctors/{doctorId}/slots")
    Call<List<TimeSlotDto>> getExistingSlots(
            @Path("doctorId") long doctorId
    );

    /**
     * 의료진의 진료 일정을 등록, 수정 또는 삭제한다.
     *
     * 요청 데이터의 action 값에 따라 서버에서
     * CREATE, UPDATE, DELETE 작업을 구분하여 처리한다.
     *
     * @param doctorId 일정을 관리할 의료진의 고유 번호
     * @param request 일정 변경 작업 및 일정 정보
     * @return 일정 변경 성공 여부를 포함하는 API 호출 객체
     */
    @POST("doctors/{doctorId}/slots")
    Call<SuccessResponse> applySchedule(
            @Path("doctorId") long doctorId,
            @Body ScheduleRequest request
    );

    /**
     * 서버에 전달할 일정 변경 요청 데이터 클래스.
     *
     * Gson을 통해 JSON 형식으로 변환되어
     * HTTP POST 요청의 본문으로 전달된다.
     */
    class ScheduleRequest {

        /**
         * 일정 변경 작업의 종류.
         * CREATE: 등록
         * UPDATE: 수정
         * DELETE: 삭제
         */
        public String action;

        /**
         * 변경 대상 진료 일정 정보.
         * 일정 번호, 시작 시간 및 종료 시간 등을 포함한다.
         */
        public TimeSlotDto slot;

        /**
         * 일정 변경 요청 객체를 생성한다.
         *
         * @param action 수행할 일정 변경 작업
         * @param slot 변경 대상 진료 일정 정보
         */
        public ScheduleRequest(
                String action,
                TimeSlotDto slot
        ) {
            this.action = action;
            this.slot = slot;
        }
    }

    /**
     * 서버의 일정 변경 처리 결과를 저장하는 응답 클래스.
     */
    class SuccessResponse {

        /**
         * 일정 변경 성공 여부.
         * true: 처리 성공
         * false: 처리 실패
         */
        public boolean success;
    }
}