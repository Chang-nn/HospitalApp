// 담당: 이동은 ④ | 예약 관리 Retrofit·JSON 계약 단위 테스트
package com.mnu.hospital.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.mnu.hospital.api.dto.ReservationDto;
import com.mnu.hospital.api.dto.ReservationStatus;
import com.mnu.hospital.api.dto.SlotStatus;
import com.mnu.hospital.api.dto.SuccessResponse;
import com.mnu.hospital.api.dto.TimeSlotDto;

import org.junit.Test;

import java.io.IOException;
import java.util.List;

import okhttp3.Request;
import okio.Buffer;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** 서버 연결 없이 예약 요청과 계약 v2.2 JSON 매핑을 검사한다. */
public class ReservationApiTest {
    private static final long SLOT_ID = 101L;
    private static final long RESERVATION_ID = 23L;
    private static final String START = "2026-12-10T09:00:00";
    private static final String END = "2026-12-10T09:30:00";

    private final Gson gson = new Gson();
    private final ReservationApi api = new Retrofit.Builder()
            .baseUrl("https://example.test/api/")
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ReservationApi.class);

    @Test
    public void requestsAvailabilityForSelectedSlot() {
        assertRequest(api.checkAvailability(SLOT_ID), "GET", "/api/slots/101/availability");
    }

    @Test
    public void requestsOwnReservations() {
        assertRequest(api.getMyReservations(), "GET", "/api/reservations/me");
    }

    @Test
    public void requestsChangeableSlotsForReservation() {
        assertRequest(api.getChangeableSlots(RESERVATION_ID), "GET", "/api/reservations/23/changeable-slots");
    }

    @Test
    public void requestsCancellationForReservationWithEmptyBody() {
        Request request = assertRequest(api.cancelReservation(RESERVATION_ID),
                "POST", "/api/reservations/23/cancel");
        assertEquals("", requestBody(request));
    }

    @Test
    public void sendsConfirmedSlotAndDisplayedTimesInJson() {
        Request request = assertRequest(api.confirmReservation(new ReservationApi.SlotRequest(SLOT_ID, START, END)),
                "POST", "/api/reservations");
        assertSlotBody(request);
    }

    @Test
    public void sendsChangedSlotAndDisplayedTimesInJson() {
        Request request = assertRequest(
                api.changeReservation(RESERVATION_ID, new ReservationApi.SlotRequest(SLOT_ID, START, END)),
                "PUT", "/api/reservations/23");
        assertSlotBody(request);
    }

    @Test
    public void readsAvailabilityDetailsEvenWhenSlotIsUnavailable() {
        for (boolean expected : new boolean[] {true, false}) {
            String json = """
                    {"available": %s, "slotId": 101, "doctorId": 7, "doctorName": "김하늘",
                     "departmentName": "내과", "startAt": "%s", "endAt": "%s"}
                    """.formatted(expected, START, END);
            ReservationApi.Availability slot = gson.fromJson(json, ReservationApi.Availability.class);

            assertEquals(expected, slot.available);
            assertEquals(Long.valueOf(SLOT_ID), slot.slotId);
            assertEquals(Long.valueOf(7), slot.doctorId);
            assertEquals("김하늘", slot.doctorName);
            assertEquals("내과", slot.departmentName);
            assertEquals(START, slot.startAt);
            assertEquals(END, slot.endAt);
        }
    }

    @Test
    public void readsConfirmedAndCanceledReservationsForHistory() {
        String json = """
                [{"reservationId": 23, "slotId": 101, "doctorId": 7, "doctorName": "김하늘",
                  "departmentName": "내과", "startAt": "%s", "endAt": "%s", "status": "CONFIRMED"},
                 {"reservationId": 24, "slotId": 102, "doctorId": 7, "doctorName": "김하늘",
                  "departmentName": "내과", "startAt": "2026-12-10T08:00:00",
                  "endAt": "2026-12-10T08:30:00", "status": "CANCELED"}]
                """.formatted(START, END);
        List<ReservationDto> reservations = gson.fromJson(json, new TypeToken<List<ReservationDto>>() {}.getType());

        assertEquals(2, reservations.size());
        ReservationDto confirmed = reservations.get(0);
        assertEquals(Long.valueOf(RESERVATION_ID), confirmed.reservationId);
        assertEquals(Long.valueOf(SLOT_ID), confirmed.slotId);
        assertEquals(Long.valueOf(7), confirmed.doctorId);
        assertEquals("김하늘", confirmed.doctorName);
        assertEquals("내과", confirmed.departmentName);
        assertEquals(START, confirmed.startAt);
        assertEquals(END, confirmed.endAt);
        assertEquals(ReservationStatus.CONFIRMED, confirmed.status);
        assertEquals(ReservationStatus.CANCELED, reservations.get(1).status);
    }

    @Test
    public void readsChangeableSlotIdAndTimes() {
        String json = """
                [{"slotId": 101, "doctorId": 7, "startAt": "%s", "endAt": "%s", "status": "AVAILABLE"}]
                """.formatted(START, END);
        List<TimeSlotDto> slots = gson.fromJson(json, new TypeToken<List<TimeSlotDto>>() {}.getType());

        assertEquals(1, slots.size());
        TimeSlotDto slot = slots.get(0);
        assertEquals(Long.valueOf(SLOT_ID), slot.slotId);
        assertEquals(START, slot.startAt);
        assertEquals(END, slot.endAt);
        assertEquals(SlotStatus.AVAILABLE, slot.status);
    }

    @Test
    public void readsCancellationSuccessFlag() {
        SuccessResponse response = gson.fromJson("{\"success\":true}", SuccessResponse.class);
        assertTrue(response.success);
    }

    private static Request assertRequest(Call<?> call, String method, String path) {
        Request request = call.request();
        assertEquals(method, request.method());
        assertEquals(path, request.url().encodedPath());
        return request;
    }

    private void assertSlotBody(Request request) {
        JsonObject expected = new JsonObject();
        expected.addProperty("slotId", SLOT_ID);
        expected.addProperty("startAt", START);
        expected.addProperty("endAt", END);

        assertEquals(expected, gson.fromJson(requestBody(request), JsonObject.class));
        assertNull(request.header("X-Slot-Start-At"));
        assertNull(request.header("X-Slot-End-At"));
    }

    private static String requestBody(Request request) {
        Buffer body = new Buffer();
        try {
            request.body().writeTo(body);
        } catch (IOException error) {
            throw new AssertionError("테스트 요청 본문을 읽을 수 없습니다.", error);
        }
        return body.readUtf8();
    }
}
