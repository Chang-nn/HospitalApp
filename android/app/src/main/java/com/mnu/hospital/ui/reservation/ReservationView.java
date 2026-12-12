// 담당: 이동은 ④
package com.mnu.hospital.ui.reservation;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.mnu.hospital.R;
import com.mnu.hospital.api.ApiCallback;
import com.mnu.hospital.api.ApiClient;
import com.mnu.hospital.api.DateTimeText;
import com.mnu.hospital.api.Extras;
import com.mnu.hospital.api.ReservationApi;
import com.mnu.hospital.api.dto.ErrorResponse;
import com.mnu.hospital.api.dto.ReservationDto;
import com.mnu.hospital.api.dto.ReservationStatus;
import com.mnu.hospital.api.dto.TimeSlotDto;
import com.mnu.hospital.ui.common.ConfirmSheet;
import com.mnu.hospital.ui.common.HospitalActivity;
import com.mnu.hospital.ui.common.Notice;
import com.mnu.hospital.ui.common.SelectSheet;
import com.mnu.hospital.ui.schedule.ScheduleView;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** 일정에서 슬롯을 받으면 확정 화면을, 메뉴에서 진입하면 본인 예약 목록을 보여 준다. */
public class ReservationView extends HospitalActivity {
    private static final ZoneId HOSPITAL_ZONE = ZoneId.of("Asia/Seoul");
    private static final String SELECTED_ID = "selectedReservationId";

    private final ReservationApi api = ApiClient.create(ReservationApi.class);
    private ScrollView scroll;
    private LinearLayout content;
    private TextView heading;
    private TextView message;
    private View progress;
    private Button primary;
    private Button secondary;
    private Button backToList;
    private Button retry;
    private Call<?> pending;
    private ReservationDto selected;
    private Long requestedSelection;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reservation);
        setTitle(R.string.title_reservation);
        scroll = findViewById(R.id.reservationScroll);
        content = findViewById(R.id.reservationContent);
        heading = findViewById(R.id.reservationHeading);
        message = findViewById(R.id.reservationMessage);
        progress = findViewById(R.id.reservationProgress);
        primary = findViewById(R.id.reservationPrimary);
        secondary = findViewById(R.id.reservationSecondary);
        backToList = findViewById(R.id.reservationBackToList);
        retry = findViewById(R.id.reservationRetry);
        backToList.setOnClickListener(view -> showMyReservations());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (selected == null) {
                    finish();
                } else {
                    showMyReservations();
                }
            }
        });

        if (savedInstanceState != null && savedInstanceState.containsKey(SELECTED_ID)) {
            requestedSelection = savedInstanceState.getLong(SELECTED_ID);
        }
        if (getIntent().hasExtra(Extras.SLOT_ID)) {
            inputReservation();
        } else {
            loadMyReservations();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        Long id = selected == null ? requestedSelection : selected.reservationId;
        if (id != null) {
            state.putLong(SELECTED_ID, id);
        }
    }

    @Override
    protected void onDestroy() {
        cancelPending();
        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {
        if (selected != null) {
            showMyReservations();
        } else {
            finish();
        }
        return true;
    }

    private void inputReservation() {
        showScreen(R.string.reservation_confirm_title);
        long slotId = getIntent().getLongExtra(Extras.SLOT_ID, 0L);
        setRetry(this::inputReservation);
        request(api.checkAvailability(slotId), availability -> {
            if (availability == null || availability.slotId == null || availability.slotId != slotId
                    || availability.doctorId == null || availability.doctorName == null
                    || availability.departmentName == null || availability.startAt == null
                    || availability.endAt == null) {
                showMessage(R.string.reservation_slot_details_missing);
                return;
            }
            retry.setVisibility(View.GONE);
            if (!availability.available) {
                showMessage(R.string.reservation_slot_unavailable);
                return;
            }
            addSummary(availability.doctorName, availability.departmentName,
                    availability.startAt, availability.endAt, null);
            showAction(primary, R.string.reservation_confirm_button, () -> confirmFinal(
                    availability.slotId, availability.startAt, availability.endAt));
        }, this::showLoadError);
    }

    /** 화면에 표시했던 시각을 함께 보내고 충돌이 발생하면 이전 화면으로 돌아간다. */
    private void confirmFinal(long slotId, String startAt, String endAt) {
        confirm(R.string.reservation_confirm_question, R.string.reservation_confirm_button, () ->
                request(api.confirmReservation(new ReservationApi.SlotRequest(slotId, startAt, endAt)),
                        result -> {
                            toast(R.string.reservation_confirmed);
                            Intent intent = new Intent(getIntent());
                            intent.removeExtra(Extras.SLOT_ID);
                            setIntent(intent);
                            showConfirmedReservation(result);
                        }, error -> {
                            if ("SLOT_UNAVAILABLE".equals(error.code)) {
                                finish();
                            }
                        }));
    }

    private void showMyReservations() {
        requestedSelection = null;
        loadMyReservations();
    }

    private void loadMyReservations() {
        selected = null;
        showScreen(R.string.reservation_list_title);
        setRetry(this::loadMyReservations);
        request(api.getMyReservations(), reservations -> {
            retry.setVisibility(View.GONE);
            if (requestedSelection != null) {
                for (ReservationDto reservation : reservations) {
                    if (requestedSelection.equals(reservation.reservationId)) {
                        requestedSelection = null;
                        selectReservation(reservation);
                        return;
                    }
                }
                requestedSelection = null;
            }
            if (reservations.isEmpty()) {
                showMessage(R.string.reservation_list_empty);
                // 빈 목록에서 바로 일정 조회로
                showAction(primary, R.string.reservation_go_schedule,
                        () -> {
                            // 예약을 마치고 돌아왔을 때 빈 목록이 남지 않도록 이 화면은 닫는다
                            startActivity(new Intent(this, ScheduleView.class));
                            finish();
                        });
            }
            // 앞으로 받을 예약은 가까운 순으로 위에, 지난·취소된 예약은 최근 순으로 아래에 나눠 보여 준다
            List<ReservationDto> upcoming = new ArrayList<>();
            List<ReservationDto> history = new ArrayList<>();
            for (ReservationDto reservation : reservations) {
                if (reservation.status == ReservationStatus.CONFIRMED && isFuture(reservation.startAt)) {
                    upcoming.add(reservation);
                } else {
                    history.add(reservation);
                }
            }
            upcoming.sort((a, b) -> String.valueOf(a.startAt).compareTo(String.valueOf(b.startAt)));
            addSection(getString(R.string.reservation_section_upcoming, upcoming.size()), upcoming);
            addSection(getString(R.string.reservation_section_history, history.size()), history);
        }, this::showLoadError);
    }

    /**
     * 내 예약 목록의 한 구역(제목 + 예약 줄)을 그린다. 비어 있는 구역은 그리지 않는다.
     *
     * @param title 구역 제목 (예: "예정된 예약 (2)")
     * @param reservations 이 구역에 넣을 예약
     */
    private void addSection(String title, List<ReservationDto> reservations) {
        if (reservations.isEmpty()) {
            return;
        }
        TextView header = new TextView(this);
        header.setText(title);
        header.setTextAppearance(R.style.TextAppearance_Hospital_Subtitle);
        int top = content.getChildCount() == 0 ? 0 : getResources().getDimensionPixelSize(R.dimen.space_xl);
        header.setPadding(0, top, 0, getResources().getDimensionPixelSize(R.dimen.space_s));
        ViewCompat.setAccessibilityHeading(header, true);
        content.addView(header);
        for (ReservationDto reservation : reservations) {
            View row = addSummary(reservation.doctorName, reservation.departmentName,
                    reservation.startAt, reservation.endAt, reservation.status);
            row.setFocusable(true);
            row.setOnClickListener(view -> selectReservation(reservation));
        }
    }

    private void selectReservation(ReservationDto reservation) {
        selected = reservation;
        showReservationDetail();
    }

    private void showReservationDetail() {
        showScreen(R.string.reservation_detail_title);
        ReservationDto reservation = selected;
        addSummary(reservation.doctorName, reservation.departmentName,
                reservation.startAt, reservation.endAt, reservation.status);
        backToList.setVisibility(View.VISIBLE);
        if (reservation.status == ReservationStatus.CONFIRMED && isFuture(reservation.startAt)) {
            showAction(primary, R.string.reservation_change_button, this::requestChange);
            showAction(secondary, R.string.reservation_cancel_button, this::selectCancelTarget);
        }
    }

    /**
     * 예약을 확정한 직후: 목록 대신 방금 만든 예약을 "예약 완료" 제목과 안내 문구로 바로 보여 준다.
     * [목록으로]를 누르면 내 예약 목록으로 간다.
     *
     * @param reservation 서버가 돌려준 새 예약 (없으면 목록을 보여 준다)
     */
    private void showConfirmedReservation(ReservationDto reservation) {
        if (reservation == null) {
            showMyReservations();
            return;
        }
        selected = reservation;
        showReservationDetail();
        heading.setText(R.string.reservation_done_title);
        showMessage(R.string.reservation_done_message);
    }

    private void requestChange() {
        ReservationDto reservation = selected;
        request(api.getChangeableSlots(reservation.reservationId), slots -> {
            if (slots.isEmpty()) {
                showMessage(R.string.reservation_change_empty);
                return;
            }
            showSlotChoices(reservation, slots);
        }, error -> {});
    }

    /** 변경할 시간을 한 줄에 하나씩 세로 목록 시트로 보여 주고, 고르면 확인 시트를 띄운다. */
    private void showSlotChoices(ReservationDto reservation, List<TimeSlotDto> slots) {
        List<String> labels = new ArrayList<>();
        for (TimeSlotDto slot : slots) {
            labels.add(formatTime(slot.startAt, slot.endAt));
        }
        SelectSheet.show(this, getText(R.string.reservation_change_title), labels, -1, index -> {
            TimeSlotDto slot = slots.get(index);
            String question = getString(R.string.reservation_change_question, labels.get(index));
            confirm(question, R.string.reservation_change_button, () ->
                    request(api.changeReservation(reservation.reservationId,
                                    new ReservationApi.SlotRequest(slot.slotId, slot.startAt, slot.endAt)),
                            updated -> {
                                toast(R.string.reservation_changed);
                                selectReservation(updated);
                            }, error -> {}));
        });
    }

    private void selectCancelTarget() {
        ReservationDto reservation = selected;
        confirm(R.string.reservation_cancel_question, R.string.reservation_cancel_button, () ->
                request(api.cancelReservation(reservation.reservationId), result -> {
                    toast(R.string.reservation_canceled);
                    showMyReservations();
                }, error -> {}));
    }

    private void showScreen(int title) {
        cancelPending();
        heading.setText(title);
        content.removeAllViews();
        message.setVisibility(View.GONE);
        primary.setVisibility(View.GONE);
        secondary.setVisibility(View.GONE);
        backToList.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        setLoading(false);
        scroll.scrollTo(0, 0);
    }

    private View addSummary(String doctor, String department, String start, String end,
                            ReservationStatus status) {
        View row = getLayoutInflater().inflate(R.layout.item_reservation_summary, content, false);
        ((TextView) row.findViewById(R.id.reservationRowDoctor)).setText(doctor);
        ((TextView) row.findViewById(R.id.reservationRowDepartment)).setText(department);
        ((TextView) row.findViewById(R.id.reservationRowTime)).setText(formatTime(start, end));
        TextView badge = row.findViewById(R.id.reservationRowStatus);
        if (status == ReservationStatus.CANCELED) {
            setBadge(badge, R.string.reservation_status_canceled, R.color.emergency_container, R.color.emergency);
        } else if (status == ReservationStatus.CONFIRMED && isFuture(start)) {
            setBadge(badge, R.string.reservation_status_confirmed, R.color.success_container, R.color.success);
        } else if (status == ReservationStatus.CONFIRMED) {
            setBadge(badge, R.string.reservation_status_past, R.color.surface_variant, R.color.text_tertiary);
        }
        content.addView(row);
        return row;
    }

    private void setBadge(TextView badge, int label, int background, int text) {
        badge.setText(label);
        ViewCompat.setBackgroundTintList(badge, ContextCompat.getColorStateList(this, background));
        badge.setTextColor(ContextCompat.getColor(this, text));
        badge.setVisibility(View.VISIBLE);
    }

    private String formatTime(String start, String end) {
        return getString(R.string.reservation_time_range, DateTimeText.dateTime(start), DateTimeText.time(end));
    }

    private boolean isFuture(String start) {
        try {
            return start != null && LocalDateTime.parse(start).isAfter(LocalDateTime.now(HOSPITAL_ZONE));
        } catch (DateTimeParseException ex) {
            return false;
        }
    }

    private void showAction(Button button, int label, Runnable action) {
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        button.setVisibility(View.VISIBLE);
    }

    private void setRetry(Runnable action) {
        retry.setOnClickListener(view -> action.run());
        retry.setVisibility(View.VISIBLE);
    }

    private void showMessage(int text) {
        message.setText(text);
        message.setVisibility(View.VISIBLE);
    }

    private void showLoadError(ErrorResponse.Error error) {
        message.setText(error.message);
        message.setVisibility(View.VISIBLE);
    }

    private void confirm(int question, int action, Runnable callback) {
        confirm(getString(question), action, callback);
    }

    /** 확인 시트 — 예약 취소는 되돌릴 수 없으므로 빨간 버튼으로 보인다. */
    private void confirm(String question, int action, Runnable callback) {
        new ConfirmSheet(this)
                .title(question)
                .cancelText(R.string.reservation_close)
                .confirm(action, action == R.string.reservation_cancel_button)
                .onConfirm(input -> callback.run())
                .show();
    }

    private void toast(int text) {
        Notice.show(this, text);
    }

    private void cancelPending() {
        if (pending != null) {
            Call<?> abandoned = pending;
            pending = null;
            abandoned.cancel();
        }
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        primary.setEnabled(!loading);
        secondary.setEnabled(!loading);
        retry.setEnabled(!loading);
    }

    /** 화면이 떠 있는 동안 현재 요청의 결과만 반영하고 공통 오류 처리를 적용한다. */
    private <T> void request(Call<T> call, Consumer<T> success, Consumer<ErrorResponse.Error> error) {
        if (pending != null) {
            return;
        }
        pending = call;
        setLoading(true);
        call.enqueue(new Callback<T>() {
            private final ApiCallback<T> common = new ApiCallback<T>(ReservationView.this) {
                @Override
                public void onComplete() {
                    pending = null;
                    setLoading(false);
                }

                @Override
                public void onSuccess(T body) {
                    success.accept(body);
                }

                @Override
                public void onError(ErrorResponse.Error responseError) {
                    super.onError(responseError);
                    error.accept(responseError);
                }
            };

            @Override
            public void onResponse(Call<T> finished, Response<T> response) {
                if (pending == finished) {
                    common.onResponse(finished, response);
                }
            }

            @Override
            public void onFailure(Call<T> finished, Throwable failure) {
                if (pending == finished) {
                    common.onFailure(finished, failure);
                }
            }
        });
    }
}
