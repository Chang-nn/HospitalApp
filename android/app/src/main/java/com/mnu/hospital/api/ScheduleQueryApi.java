// 담당: 최비아 ③
package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.DepartmentDto;
import com.mnu.hospital.api.dto.DoctorDto;
import com.mnu.hospital.api.dto.TimeSlotDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Path;
import retrofit2.http.Query;

public interface ScheduleQueryApi {
    @GET("departments")
    Call<List<DepartmentDto>> getDepartments();

    @GET("departments/{departmentId}/doctors")
    Call<List<DoctorDto>> getDoctors(@Path("departmentId") long departmentId);

    @GET("doctors/{doctorId}/available-dates")
    Call<List<String>> getAvailableDates(@Path("doctorId") long doctorId);

    @GET("doctors/{doctorId}/available-slots")
    Call<List<TimeSlotDto>> getAvailableSlots(@Path("doctorId") long doctorId,
                                             @Query("date") String date);

    @GET("doctors/me/slots")
    Call<List<TimeSlotDto>> getMySlots();
}
