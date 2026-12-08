// 담당: 최비아 ③
package com.mnu.hospital.ui.schedule;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;
import com.mnu.hospital.api.ApiCallback;
import com.mnu.hospital.api.ApiClient;
import com.mnu.hospital.api.DateTimeText;
import com.mnu.hospital.api.Extras;
import com.mnu.hospital.api.ScheduleQueryApi;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.api.dto.DoctorDto;
import com.mnu.hospital.api.dto.MemberRole;
import com.mnu.hospital.api.dto.SlotStatus;
import com.mnu.hospital.api.dto.TimeSlotDto;
import com.mnu.hospital.ui.reservation.ReservationView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ScheduleView extends AppCompatActivity {
    private enum Step { DEPARTMENTS, DOCTORS, DATES, TIMES, MY_SCHEDULE }

    private ScheduleQueryApi api;
    private ListView list;
    private TextView heading;
    private TextView emptyMessage;
    private ProgressBar loading;
    private Button retry;
    private Button mySchedule;
    private OnBackPressedCallback back;
    private Step step;
    private long departmentId;
    private long doctorId;
    private String day;
    private Call<?> activeCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule);
        setTitle(R.string.title_schedule);
        api = ApiClient.create(ScheduleQueryApi.class);

        list = findViewById(R.id.schedule_list);
        heading = findViewById(R.id.schedule_heading);
        emptyMessage = findViewById(R.id.schedule_empty);
        loading = findViewById(R.id.schedule_loading);
        retry = findViewById(R.id.schedule_retry);
        mySchedule = findViewById(R.id.schedule_my_slots);
        mySchedule.setOnClickListener(v -> showMySchedule());
        retry.setOnClickListener(v -> showStep());

        back = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                switch (step) {
                    case DOCTORS:
                    case MY_SCHEDULE:
                        showDepartments();
                        break;
                    case DATES:
                        showDoctorsByDepartment(departmentId);
                        break;
                    case TIMES:
                        showDates();
                        break;
                    default:
                        break;
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, back);

        if (savedInstanceState == null) {
            long requestedDepartment = getIntent().getLongExtra(Extras.DEPARTMENT_ID, -1L);
            if (requestedDepartment > 0) {
                showDoctorsByDepartment(requestedDepartment);
            } else {
                showDepartments();
            }
        } else {
            step = Step.valueOf(savedInstanceState.getString("step"));
            departmentId = savedInstanceState.getLong(Extras.DEPARTMENT_ID);
            doctorId = savedInstanceState.getLong("doctorId");
            day = savedInstanceState.getString("day");
            showStep();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("step", step.name());
        outState.putLong(Extras.DEPARTMENT_ID, departmentId);
        outState.putLong("doctorId", doctorId);
        outState.putString("day", day);
    }

    @Override
    protected void onDestroy() {
        if (activeCall != null) {
            activeCall.cancel();
            activeCall = null;
        }
        super.onDestroy();
    }

    private void showDepartments() {
        step = Step.DEPARTMENTS;
        showStep();
    }

    private void showDoctorsByDepartment(long selectedDepartmentId) {
        departmentId = selectedDepartmentId;
        step = Step.DOCTORS;
        showStep();
    }

    private void selectDoctor(DoctorDto doctor) {
        doctorId = doctor.doctorId;
        showDates();
    }

    private void showDates() {
        step = Step.DATES;
        showStep();
    }

    private void selectDate(String selectedDay) {
        day = selectedDay;
        step = Step.TIMES;
        showStep();
    }

    private void selectTime(TimeSlotDto slot) {
        forwardToReservation(slot.slotId);
    }

    private void forwardToReservation(long slotId) {
        Intent intent = new Intent(this, ReservationView.class);
        intent.putExtra(Extras.SLOT_ID, slotId);
        startActivity(intent);
    }

    private void showMySchedule() {
        step = Step.MY_SCHEDULE;
        showStep();
    }

    private void showStep() {
        back.setEnabled(step != Step.DEPARTMENTS);
        mySchedule.setVisibility(step == Step.DEPARTMENTS && TokenStore.getRole() == MemberRole.DOCTOR
                ? View.VISIBLE : View.GONE);
        switch (step) {
            case DEPARTMENTS:
                load(api.getDepartments(), R.string.schedule_choose_department, R.string.schedule_no_departments,
                        item -> item.name, item -> showDoctorsByDepartment(item.departmentId));
                break;
            case DOCTORS:
                load(api.getDoctors(departmentId), R.string.schedule_choose_doctor, R.string.schedule_no_doctors,
                        item -> item.name, this::selectDoctor);
                break;
            case DATES:
                load(api.getAvailableDates(doctorId), R.string.schedule_choose_date, R.string.schedule_no_times,
                        DateTimeText::date, this::selectDate);
                break;
            case TIMES:
                load(api.getAvailableSlots(doctorId, day), R.string.schedule_choose_time, R.string.schedule_no_times,
                        item -> DateTimeText.dateTime(item.startAt), this::selectTime);
                break;
            case MY_SCHEDULE:
                load(api.getMySlots(), R.string.schedule_my_slots, R.string.schedule_no_my_slots,
                        this::formatMySlot, null);
                break;
        }
    }

    private String formatMySlot(TimeSlotDto slot) {
        int status = slot.status == SlotStatus.BOOKED ? R.string.schedule_booked : R.string.schedule_available;
        return getString(R.string.schedule_slot_summary,
                DateTimeText.dateTime(slot.startAt), DateTimeText.time(slot.endAt), getString(status));
    }

    private <T> void load(Call<List<T>> call, int title, int emptyText,
                          Function<T, String> label, Consumer<T> select) {
        if (activeCall != null) {
            activeCall.cancel();
        }
        activeCall = call;
        heading.setText(title);
        list.setAdapter(null);
        list.setOnItemClickListener(null);
        emptyMessage.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        loading.setVisibility(View.VISIBLE);

        ApiCallback<List<T>> result = new ApiCallback<List<T>>(this) {
            @Override
            public void onComplete() {
                loading.setVisibility(View.GONE);
                retry.setVisibility(View.VISIBLE);
            }

            @Override
            public void onSuccess(List<T> items) {
                if (items == null) {
                    return;
                }
                retry.setVisibility(View.GONE);
                if (items.isEmpty()) {
                    emptyMessage.setText(emptyText);
                    emptyMessage.setVisibility(View.VISIBLE);
                    return;
                }
                List<String> rows = new ArrayList<>(items.size());
                for (T item : items) {
                    rows.add(label.apply(item));
                }
                list.setAdapter(new ArrayAdapter<>(ScheduleView.this, android.R.layout.simple_list_item_1, rows));
                if (select != null) {
                    list.setOnItemClickListener((parent, view, position, id) -> select.accept(items.get(position)));
                }
            }
        };
        call.enqueue(new Callback<List<T>>() {
            @Override
            public void onResponse(Call<List<T>> request, Response<List<T>> response) {
                if (activeCall == request) {
                    result.onResponse(request, response);
                }
            }

            @Override
            public void onFailure(Call<List<T>> request, Throwable error) {
                if (activeCall == request) {
                    result.onFailure(request, error);
                }
            }
        });
    }
}
