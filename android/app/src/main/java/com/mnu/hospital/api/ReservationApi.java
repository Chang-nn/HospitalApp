package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.ReservationDto;
import com.mnu.hospital.api.dto.SuccessResponse;
import com.mnu.hospital.api.dto.TimeSlotDto;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;

public interface ReservationApi {
    @GET("slots/{slotId}/availability")
    Call<Availability> checkAvailability(@Path("slotId") long slotId);

    @POST("reservations")
    Call<ReservationDto> confirmReservation(@Body SlotRequest request,
                                            @Header("X-Slot-Start-At") String startAt,
                                            @Header("X-Slot-End-At") String endAt);

    @GET("reservations/me")
    Call<List<ReservationDto>> getMyReservations();

    @GET("reservations/{reservationId}/changeable-slots")
    Call<List<TimeSlotDto>> getChangeableSlots(@Path("reservationId") long reservationId);

    @PUT("reservations/{reservationId}")
    Call<ReservationDto> changeReservation(@Path("reservationId") long reservationId,
                                          @Body SlotRequest request,
                                          @Header("X-Slot-Start-At") String startAt,
                                          @Header("X-Slot-End-At") String endAt);

    @POST("reservations/{reservationId}/cancel")
    Call<SuccessResponse> cancelReservation(@Path("reservationId") long reservationId);

    class Availability {
        public boolean available;
    }

    class SlotRequest {
        public final long slotId;

        public SlotRequest(long slotId) {
            this.slotId = slotId;
        }
    }
}
