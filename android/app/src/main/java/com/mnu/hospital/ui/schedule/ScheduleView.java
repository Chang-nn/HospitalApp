// 담당: 최비아 ③
package com.mnu.hospital.ui.schedule;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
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

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ScheduleView extends AppCompatActivity {
    private enum Step { DEPARTMENTS, DOCTORS, DATES, TIMES, MY_SCHEDULE }

    private ScheduleQueryApi api;
    private RecyclerView list;
    private View chipScroll;
    private ChipGroup chips;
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
        list.setLayoutManager(new LinearLayoutManager(this));
        chipScroll = findViewById(R.id.schedule_chip_scroll);
        chips = findViewById(R.id.schedule_chips);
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
    public boolean onSupportNavigateUp() {
        getOnBackPressedDispatcher().onBackPressed();
        return true;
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
                load(api.getAvailableDates(doctorId), R.string.schedule_choose_date, R.string.schedule_no_dates,
                        DateTimeText::date, this::selectDate);
                break;
            case TIMES:
                load(api.getAvailableSlots(doctorId, day), R.string.schedule_choose_time, R.string.schedule_no_times,
                        item -> DateTimeText.dateTime(item.startAt), this::selectTime);
                break;
            case MY_SCHEDULE:
                load(api.getMySlots(), R.string.schedule_my_slots, R.string.schedule_no_my_slots,
                        this::formatMySlot, null, slot -> slot.status);
                break;
        }
    }

    private String formatMySlot(TimeSlotDto slot) {
        return getString(R.string.schedule_slot_summary,
                DateTimeText.dateTime(slot.startAt), DateTimeText.time(slot.endAt));
    }

    private <T> void load(Call<List<T>> call, int title, int emptyText,
                          Function<T, String> label, Consumer<T> select) {
        load(call, title, emptyText, label, select, null);
    }

    private <T> void load(Call<List<T>> call, int title, int emptyText,
                          Function<T, String> label, Consumer<T> select, Function<T, SlotStatus> status) {
        if (activeCall != null) {
            activeCall.cancel();
        }
        activeCall = call;
        heading.setText(title);
        list.setAdapter(null);
        list.setVisibility(View.GONE);
        chips.removeAllViews();
        chipScroll.scrollTo(0, 0);
        chipScroll.setVisibility(View.GONE);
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
                if (step == Step.DATES || step == Step.TIMES) {
                    showChips(items, label, select);
                } else {
                    showCards(items, label, select, status);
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

    private <T> void showChips(List<T> items, Function<T, String> label, Consumer<T> select) {
        for (T item : items) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_schedule_chip, chips, false);
            chip.setText(label.apply(item));
            chips.addView(chip);
            chip.setOnClickListener(v -> select.accept(item));
        }
        chipScroll.setVisibility(View.VISIBLE);
    }

    private <T> void showCards(List<T> items, Function<T, String> label, Consumer<T> select,
                               Function<T, SlotStatus> status) {
        int layout = select == null ? R.layout.item_schedule_entry : R.layout.item_schedule_choice;
        list.setAdapter(new RecyclerView.Adapter<ScheduleCard>() {
            @NonNull
            @Override
            public ScheduleCard onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                MaterialCardView card = (MaterialCardView) getLayoutInflater().inflate(layout, parent, false);
                return new ScheduleCard(card);
            }

            @Override
            public void onBindViewHolder(@NonNull ScheduleCard holder, int position) {
                T item = items.get(position);
                holder.text.setText(label.apply(item));
                if (status != null) {
                    SlotStatus slotStatus = status.apply(item);
                    holder.availableBadge.setVisibility(slotStatus == SlotStatus.AVAILABLE ? View.VISIBLE : View.GONE);
                    holder.bookedBadge.setVisibility(slotStatus == SlotStatus.BOOKED ? View.VISIBLE : View.GONE);
                }
                if (select != null) {
                    holder.card.setChecked(false);
                    holder.card.setOnClickListener(v -> {
                        holder.card.setChecked(true);
                        select.accept(item);
                    });
                }
            }

            @Override
            public int getItemCount() {
                return items.size();
            }
        });
        list.setVisibility(View.VISIBLE);
    }

    private static class ScheduleCard extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView text;
        final View availableBadge;
        final View bookedBadge;

        ScheduleCard(MaterialCardView card) {
            super(card);
            this.card = card;
            text = card.findViewById(R.id.schedule_item_text);
            availableBadge = card.findViewById(R.id.schedule_available_badge);
            bookedBadge = card.findViewById(R.id.schedule_booked_badge);
        }
    }
}
