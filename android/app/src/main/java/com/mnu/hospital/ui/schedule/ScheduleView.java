// 담당: 최비아 ③
package com.mnu.hospital.ui.schedule;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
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
import com.mnu.hospital.ui.common.HospitalActivity;
import com.mnu.hospital.ui.reservation.ReservationView;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * 진료과, 의료진, 날짜, 시간을 차례로 선택하는 일정 조회 화면.
 * 추천 결과에서 {@link Extras#DEPARTMENT_ID}를 받으면 의료진 선택부터 시작한다.
 * 로그인한 의료진은 본인 일정을 별도로 조회할 수 있다.
 * 진료과·의료진·날짜·시간 모두 한 줄에 하나씩 세로 카드 목록으로 보여 준다.
 * 시간을 고르면 바로 예약 화면으로 가지 않고, 고른 일정을 확인 시트로 먼저 보여 준다.
 * 이미 예약된 시간은 "예약 마감" 회색 카드로 보이고 누를 수 없다.
 * 화면 위에는 지금까지 고른 것(진료과 › 의료진 › 날짜)을, 날짜 카드에는 남은 자리 수를 보여 준다.
 */
public class ScheduleView extends HospitalActivity {
    private enum Step { DEPARTMENTS, DOCTORS, DATES, TIMES, MY_SCHEDULE }

    private ScheduleQueryApi api;
    private RecyclerView list;
    private TextView heading;
    private TextView path;
    private TextView emptyMessage;
    private ProgressBar loading;
    private Button retry;
    private Button mySchedule;
    private OnBackPressedCallback back;
    private Step step;
    private long departmentId;
    private long doctorId;
    private String day;
    private String doctorName;
    private String departmentName;
    private Call<?> activeCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule);
        setTitle(R.string.title_schedule);
        api = ApiClient.create(ScheduleQueryApi.class);

        list = findViewById(R.id.schedule_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        heading = findViewById(R.id.schedule_heading);
        path = findViewById(R.id.schedule_path);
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
            doctorName = savedInstanceState.getString("doctorName");
            departmentName = savedInstanceState.getString("departmentName");
            showStep();
        }
    }

    /**
     * 상단 화살표에 시스템 뒤로 가기와 같은 단계 이동을 적용한다.
     *
     * @return 탐색 요청을 처리했으므로 {@code true}
     */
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
        outState.putString("doctorName", doctorName);
        outState.putString("departmentName", departmentName);
    }

    /**
     * 예약 화면 등에서 돌아오면 날짜·시간 목록을 다시 불러온다.
     * 방금 예약한 시간이 "예약 마감"으로, 남은 자리 수가 줄어든 값으로 바로 보이게 한다.
     */
    @Override
    protected void onRestart() {
        super.onRestart();
        if (step == Step.DATES || step == Step.TIMES || step == Step.MY_SCHEDULE) {
            showStep();
        }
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
        doctorName = doctor.name;
        departmentName = doctor.departmentName;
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
        showScheduleConfirm(slot);
    }

    /**
     * 고른 일정(의료진·진료과·날짜·시간)을 아래쪽 시트로 보여 준다.
     * [예약 신청]을 누르면 예약 화면으로, [다른 시간 보기]나 바깥을 누르면 시간 목록으로 돌아간다.
     *
     * @param slot 사용자가 고른 시간대
     */
    private void showScheduleConfirm(TimeSlotDto slot) {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = LayoutInflater.from(dialog.getContext()).inflate(R.layout.sheet_schedule_confirm, null);
        dialog.setContentView(view);

        ((TextView) view.findViewById(R.id.scheduleConfirmDoctor)).setText(doctorName);
        ((TextView) view.findViewById(R.id.scheduleConfirmDepartment)).setText(departmentName);
        ((TextView) view.findViewById(R.id.scheduleConfirmDate)).setText(DateTimeText.date(day));
        ((TextView) view.findViewById(R.id.scheduleConfirmTime)).setText(formatTime(slot));

        view.findViewById(R.id.scheduleConfirmOther).setOnClickListener(v -> dialog.cancel());
        view.findViewById(R.id.scheduleConfirmBook).setOnClickListener(v -> {
            dialog.dismiss();
            forwardToReservation(slot.slotId);
        });
        // 시간 목록으로 돌아가면 눌렀던 카드의 선택 표시를 지운다
        dialog.setOnCancelListener(d -> {
            if (list.getAdapter() != null) {
                list.getAdapter().notifyDataSetChanged();
            }
        });
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.show();
    }

    /**
     * 선택한 시간대의 ID를 {@link Extras#SLOT_ID}로 전달하며 예약 화면을 연다.
     *
     * @param slotId 사용자가 선택한 시간대 ID
     */
    private void forwardToReservation(long slotId) {
        Intent intent = new Intent(this, ReservationView.class);
        intent.putExtra(Extras.SLOT_ID, slotId);
        startActivity(intent);
    }

    private void showMySchedule() {
        step = Step.MY_SCHEDULE;
        showStep();
    }

    /** 현재 탐색 단계에 맞춰 뒤로 가기 동작과 조회 요청을 설정한다. */
    private void showStep() {
        back.setEnabled(step != Step.DEPARTMENTS);
        mySchedule.setVisibility(step == Step.DEPARTMENTS && TokenStore.getRole() == MemberRole.DOCTOR
                ? View.VISIBLE : View.GONE);
        switch (step) {
            case DEPARTMENTS:
                load(api.getDepartments(), R.string.schedule_choose_department, R.string.schedule_no_departments,
                        item -> item.name, item -> {
                            departmentName = item.name;
                            showDoctorsByDepartment(item.departmentId);
                        });
                break;
            case DOCTORS:
                load(api.getDoctors(departmentId), R.string.schedule_choose_doctor, R.string.schedule_no_doctors,
                        item -> item.name, this::selectDoctor);
                break;
            case DATES:
                load(api.getAvailableDatesWithCount(doctorId), R.string.schedule_choose_date, R.string.schedule_no_dates,
                        item -> DateTimeText.date(item.date), item -> selectDate(item.date), null,
                        item -> getString(R.string.schedule_remaining, item.availableCount));
                break;
            case TIMES:
                load(api.getSlotsWithBooked(doctorId, day), R.string.schedule_choose_time, R.string.schedule_no_times,
                        this::formatTime, this::selectTime, slot -> slot.status);
                break;
            case MY_SCHEDULE:
                load(api.getMySlots(), R.string.schedule_my_slots, R.string.schedule_no_my_slots,
                        this::formatMySlot, null, slot -> slot.status);
                break;
        }
    }

    /** 시간 선택 카드 문구 — 날짜는 이미 골랐으므로 "09:00 ~ 09:30" 처럼 시간만 보인다. */
    private String formatTime(TimeSlotDto slot) {
        return getString(R.string.schedule_slot_summary,
                DateTimeText.time(slot.startAt), DateTimeText.time(slot.endAt));
    }

    private String formatMySlot(TimeSlotDto slot) {
        return getString(R.string.schedule_slot_summary,
                DateTimeText.dateTime(slot.startAt), DateTimeText.time(slot.endAt));
    }

    private <T> void load(Call<List<T>> call, int title, int emptyText,
                          Function<T, String> label, Consumer<T> select) {
        load(call, title, emptyText, label, select, null, null);
    }

    private <T> void load(Call<List<T>> call, int title, int emptyText,
                          Function<T, String> label, Consumer<T> select, Function<T, SlotStatus> status) {
        load(call, title, emptyText, label, select, status, null);
    }

    /** 화면 위 선택 경로: 의료진 단계는 "내과", 날짜는 "내과 › 김하늘", 시간은 "내과 › 김하늘 › 12/10 (목)". */
    private void showPath() {
        List<String> parts = new java.util.ArrayList<>();
        if (step == Step.DOCTORS || step == Step.DATES || step == Step.TIMES) {
            if (departmentName != null) {
                parts.add(departmentName);
            }
        }
        if ((step == Step.DATES || step == Step.TIMES) && doctorName != null) {
            parts.add(doctorName);
        }
        if (step == Step.TIMES && day != null) {
            parts.add(DateTimeText.date(day));
        }
        path.setText(String.join(getString(R.string.schedule_path_separator), parts));
        path.setVisibility(parts.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /**
     * 현재 단계의 목록을 요청하고, 단계 이동으로 취소된 요청의 응답은 무시한다.
     *
     * @param call 목록을 조회하는 Retrofit 요청
     * @param title 단계 제목 문자열 리소스
     * @param emptyText 목록이 비었을 때 표시할 문자열 리소스
     * @param label 각 항목을 화면에 표시할 문자열로 변환하는 함수
     * @param select 항목 선택 시 실행할 동작, 읽기 전용 목록은 {@code null}
     * @param status 카드 상태를 반환하는 함수, 없으면 {@code null}.
     *               내 일정에서는 배지로, 시간 선택에서는 BOOKED 카드를 회색·누를 수 없게 하는 데 쓴다
     * @param hint 카드 오른쪽 보조 문구 (예: "5자리 남음"), 없으면 {@code null}
     * @param <T> 목록 항목의 타입
     */
    private <T> void load(Call<List<T>> call, int title, int emptyText,
                          Function<T, String> label, Consumer<T> select, Function<T, SlotStatus> status,
                          Function<T, String> hint) {
        if (activeCall != null) {
            activeCall.cancel();
        }
        activeCall = call;
        heading.setText(title);
        showPath();
        list.setAdapter(null);
        list.setVisibility(View.GONE);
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
                // 추천 결과에서 바로 들어오면 진료과 이름을 모르므로 의료진 정보에서 채워 경로에 보인다
                if (departmentName == null && !items.isEmpty() && items.get(0) instanceof DoctorDto) {
                    departmentName = ((DoctorDto) items.get(0)).departmentName;
                    showPath();
                }
                if (items.isEmpty()) {
                    emptyMessage.setText(emptyText);
                    emptyMessage.setVisibility(View.VISIBLE);
                    return;
                }
                showCards(items, label, select, status, hint);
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

    private <T> void showCards(List<T> items, Function<T, String> label, Consumer<T> select,
                               Function<T, SlotStatus> status, Function<T, String> hint) {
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
                if (holder.hint != null) {
                    String hintText = hint == null ? null : hint.apply(item);
                    holder.hint.setText(hintText);
                    holder.hint.setVisibility(hintText == null ? View.GONE : View.VISIBLE);
                }
                SlotStatus slotStatus = status == null ? null : status.apply(item);
                if (holder.availableBadge != null) {
                    holder.availableBadge.setVisibility(slotStatus == SlotStatus.AVAILABLE ? View.VISIBLE : View.GONE);
                }
                if (holder.bookedBadge != null) {
                    holder.bookedBadge.setVisibility(slotStatus == SlotStatus.BOOKED ? View.VISIBLE : View.GONE);
                }
                if (select != null) {
                    boolean booked = slotStatus == SlotStatus.BOOKED;
                    showBookable(holder, !booked);
                    holder.card.setChecked(false);
                    holder.card.setOnClickListener(booked ? null : v -> {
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

    /**
     * 고를 수 있는 카드는 흰 바탕·진한 글자로, 이미 예약된 카드는 회색 바탕·흐린 글자로 바꾸고 누를 수 없게 한다.
     *
     * @param holder   바꿀 카드
     * @param bookable 고를 수 있으면 {@code true}
     */
    private void showBookable(ScheduleCard holder, boolean bookable) {
        holder.card.setEnabled(bookable);
        holder.card.setClickable(bookable);
        holder.card.setCardBackgroundColor(bookable
                ? ContextCompat.getColorStateList(this, R.color.card_choice_background)
                : ContextCompat.getColorStateList(this, R.color.background));
        holder.text.setTextColor(ContextCompat.getColor(this, bookable ? R.color.text_primary : R.color.text_disabled));
    }

    private static class ScheduleCard extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final TextView text;
        final View availableBadge;
        final View bookedBadge;
        final TextView hint;

        ScheduleCard(MaterialCardView card) {
            super(card);
            this.card = card;
            text = card.findViewById(R.id.schedule_item_text);
            availableBadge = card.findViewById(R.id.schedule_available_badge);
            bookedBadge = card.findViewById(R.id.schedule_booked_badge);
            hint = card.findViewById(R.id.schedule_item_hint);
        }
    }
}
