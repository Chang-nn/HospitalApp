// 담당: 이동은 ④
package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.ReservationDto;
import com.mnu.hospital.api.dto.SuccessResponse;
import com.mnu.hospital.api.dto.TimeSlotDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

/** 예약 API의 경로와 계약 v2.2의 JSON 요청·응답을 정의한다. */
public interface ReservationApi {
    /** 예약 가능 여부와 함께 화면에 표시할 의료진·진료과·시각을 조회한다. */
    @GET("slots/{slotId}/availability")
    Call<Availability> checkAvailability(@Path("slotId") long slotId);

    /** 사용자가 확인한 시각의 예약을 확정한다. */
    @POST("reservations")
    Call<ReservationDto> confirmReservation(@Body SlotRequest request);

    /** 로그인한 회원의 예약 목록을 조회한다. 취소 이력도 포함한다. */
    @GET("reservations/me")
    Call<List<ReservationDto>> getMyReservations();

    /** 해당 예약을 같은 의료진의 어느 시간대로 옮길 수 있는지 조회한다. */
    @GET("reservations/{reservationId}/changeable-slots")
    Call<List<TimeSlotDto>> getChangeableSlots(@Path("reservationId") long reservationId);

    /** 대상 시간대와 사용자가 확인한 시각을 전송해 예약을 변경한다. */
    @PUT("reservations/{reservationId}")
    Call<ReservationDto> changeReservation(@Path("reservationId") long reservationId,
                                          @Body SlotRequest request);

    /** 예약을 취소하고 서버의 성공 여부를 반환한다. */
    @POST("reservations/{reservationId}/cancel")
    Call<SuccessResponse> cancelReservation(@Path("reservationId") long reservationId);

    /** 예약 가능 여부와 화면에 표시할 정보가 들어 있는 응답 본문이다. */
    class Availability {
        public boolean available;
        public Long slotId;
        public Long doctorId;
        public String doctorName;
        public String departmentName;
        public String startAt;
        public String endAt;
    }

    /** 확정·변경 요청 본문이다. 시작·종료 시각은 화면에 표시한 서버 문자열을 그대로 전달한다. */
    class SlotRequest {
        public final long slotId;
        public final String startAt;
        public final String endAt;

        public SlotRequest(long slotId, String startAt, String endAt) {
            this.slotId = slotId;
            this.startAt = startAt;
            this.endAt = endAt;
        }
    }
}
