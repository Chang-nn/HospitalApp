// 담당: 최비아 ③
package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.AvailableDateDto;
import com.mnu.hospital.api.dto.DepartmentDto;
import com.mnu.hospital.api.dto.DoctorDto;
import com.mnu.hospital.api.dto.TimeSlotDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * 진료과, 의료진, 예약 가능 시간대 및 의료진 본인 일정을 조회하는 Retrofit API.
 * 인증 토큰은 {@link ApiClient}가 요청에 추가한다.
 */
public interface ScheduleQueryApi {
    /**
     * 등록된 진료과를 조회한다.
     *
     * @return 진료과 목록을 반환하는 요청
     */
    @GET("departments")
    Call<List<DepartmentDto>> getDepartments();

    /**
     * 선택한 진료과에 소속된 의료진을 조회한다.
     *
     * @param departmentId 진료과 ID
     * @return 해당 진료과의 의료진 목록을 반환하는 요청
     */
    @GET("departments/{departmentId}/doctors")
    Call<List<DoctorDto>> getDoctors(@Path("departmentId") long departmentId);

    /**
     * 해당 의료진에게 예약 가능한 시간대가 하나 이상 있는 날짜를 조회한다.
     *
     * @param doctorId 의료진 ID
     * @return 오름차순으로 정렬된 ISO 날짜 문자열 목록을 반환하는 요청
     */
    @GET("doctors/{doctorId}/available-dates")
    Call<List<String>> getAvailableDates(@Path("doctorId") long doctorId);

    /**
     * 지정한 날짜에 해당 의료진의 예약 가능한 시간대를 조회한다.
     *
     * @param doctorId 의료진 ID
     * @param date 조회할 날짜 ({@code yyyy-MM-dd} 형식)
     * @return 시작 시각 순으로 정렬된 예약 가능 시간대 목록을 반환하는 요청
     */
    /** 예약 가능 날짜를 그날 남은 시간대 수와 함께 받는다 (날짜 카드의 "N자리 남음"). */
    @GET("doctors/{doctorId}/available-dates?withCount=true")
    Call<List<AvailableDateDto>> getAvailableDatesWithCount(@Path("doctorId") long doctorId);

    @GET("doctors/{doctorId}/available-slots")
    Call<List<TimeSlotDto>> getAvailableSlots(@Path("doctorId") long doctorId,
                                             @Query("date") String date);

    /**
     * 그날의 시간대를 예약된 것(status = BOOKED)까지 함께 받는다. 시간 선택 화면에서
     * 예약된 시간을 회색으로 보여 주고 누를 수 없게 할 때 쓴다.
     */
    @GET("doctors/{doctorId}/available-slots?includeBooked=true")
    Call<List<TimeSlotDto>> getSlotsWithBooked(@Path("doctorId") long doctorId,
                                              @Query("date") String date);

    /**
     * 로그인한 의료진의 오늘 이후 일정을 예약 상태와 관계없이 조회한다.
     *
     * @return 본인 일정 목록을 반환하는 요청
     */
    @GET("doctors/me/slots")
    Call<List<TimeSlotDto>> getMySlots();
}
