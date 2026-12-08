// 담당: 최비아 ③ | ScheduleQueryApi 단위 테스트 (JUnit 4) — 요청 주소와 응답 필드 확인 (공통 계약 9장 ③)
package com.mnu.hospital.api;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mnu.hospital.api.dto.SlotStatus;
import com.mnu.hospital.api.dto.TimeSlotDto;

import org.junit.Test;

import java.util.List;

import okhttp3.Request;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Verifies the schedule requests and response fields used by the Android screen. */
public class ScheduleQueryApiTest {
    private final Gson gson = new Gson();
    private final ScheduleQueryApi api = new Retrofit.Builder()
            .baseUrl("https://example.test/api/")
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ScheduleQueryApi.class);

    @Test
    public void requestsDepartments() {
        assertGet(api.getDepartments(), "/api/departments");
    }

    @Test
    public void requestsDoctorsForSelectedDepartment() {
        assertGet(api.getDoctors(12L), "/api/departments/12/doctors");
    }

    @Test
    public void requestsDatesForSelectedDoctor() {
        assertGet(api.getAvailableDates(34L), "/api/doctors/34/available-dates");
    }

    @Test
    public void sendsSelectedDateAsIsoQueryParameter() {
        Request request = assertGet(api.getAvailableSlots(34L, "2026-12-10"),
                "/api/doctors/34/available-slots");
        assertEquals("2026-12-10", request.url().queryParameter("date"));
    }

    @Test
    public void requestsCurrentDoctorsOwnSlots() {
        assertGet(api.getMySlots(), "/api/doctors/me/slots");
    }

    @Test
    public void readsSlotIdsTimesAndStatusesFromResponse() {
        String json = """
                [
                  {"slotId": 501, "doctorId": 34, "startAt": "2026-12-10T09:00:00",
                   "endAt": "2026-12-10T09:30:00", "status": "AVAILABLE"},
                  {"slotId": 502, "doctorId": 34, "status": "BOOKED"}
                ]
                """;
        List<TimeSlotDto> slots = gson.fromJson(json, new TypeToken<List<TimeSlotDto>>() {}.getType());

        assertEquals(2, slots.size());
        TimeSlotDto available = slots.get(0);
        assertEquals(Long.valueOf(501), available.slotId);
        assertEquals(Long.valueOf(34), available.doctorId);
        assertEquals("2026-12-10T09:00:00", available.startAt);
        assertEquals("2026-12-10T09:30:00", available.endAt);
        assertEquals(SlotStatus.AVAILABLE, available.status);
        assertEquals(SlotStatus.BOOKED, slots.get(1).status);
    }

    private static Request assertGet(Call<?> call, String expectedPath) {
        Request request = call.request();
        assertEquals("GET", request.method());
        assertEquals(expectedPath, request.url().encodedPath());
        return request;
    }
}
