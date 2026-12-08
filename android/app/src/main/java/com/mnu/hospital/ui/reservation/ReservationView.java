package com.mnu.hospital.ui.reservation;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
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

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import okhttp3.Headers;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ReservationView extends AppCompatActivity {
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
        request(api.checkAvailability(slotId), (availability, headers) -> {
            if (!availability.available) {
                showMessage(R.string.reservation_slot_unavailable);
                retry.setVisibility(View.GONE);
                return;
            }
            String doctor = headers.get("X-Slot-Doctor");
            String department = headers.get("X-Slot-Department");
            String start = headers.get("X-Slot-Start-At");
            String end = headers.get("X-Slot-End-At");
            if (doctor == null || department == null || start == null || end == null) {
                showMessage(R.string.reservation_slot_details_missing);
                return;
            }
            retry.setVisibility(View.GONE);
            addSummary(Uri.decode(doctor), Uri.decode(department), start, end, null);
            showAction(primary, R.string.reservation_confirm_button, () -> confirmFinal(slotId, start, end));
        }, this::showLoadError);
    }

    private void confirmFinal(long slotId, String startAt, String endAt) {
        confirm(R.string.reservation_confirm_question, R.string.reservation_confirm_button, () ->
                request(api.confirmReservation(new ReservationApi.SlotRequest(slotId), startAt, endAt),
                        (result, headers) -> {
                            toast(R.string.reservation_confirmed);
                            Intent intent = new Intent(getIntent());
                            intent.removeExtra(Extras.SLOT_ID);
                            setIntent(intent);
                            showMyReservations();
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
        request(api.getMyReservations(), (reservations, headers) -> {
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
            }
            for (ReservationDto reservation : reservations) {
                View row = addSummary(reservation.doctorName, reservation.departmentName,
                        reservation.startAt, reservation.endAt, reservation.status);
                row.setFocusable(true);
                row.setOnClickListener(view -> selectReservation(reservation));
            }
        }, this::showLoadError);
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

    private void requestChange() {
        ReservationDto reservation = selected;
        request(api.getChangeableSlots(reservation.reservationId), (slots, headers) -> {
            if (slots.isEmpty()) {
                showMessage(R.string.reservation_change_empty);
                return;
            }
            showSlotChoices(reservation, slots);
        }, error -> {});
    }

    private void showSlotChoices(ReservationDto reservation, List<TimeSlotDto> slots) {
        CharSequence[] labels = new CharSequence[slots.size()];
        for (int i = 0; i < slots.size(); i++) {
            TimeSlotDto slot = slots.get(i);
            labels[i] = formatTime(slot.startAt, slot.endAt);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reservation_change_title)
                .setItems(labels, (dialog, index) -> {
                    TimeSlotDto slot = slots.get(index);
                    String question = getString(R.string.reservation_change_question, labels[index]);
                    confirm(question, R.string.reservation_change_button, () ->
                            request(api.changeReservation(reservation.reservationId,
                                            new ReservationApi.SlotRequest(slot.slotId), slot.startAt, slot.endAt),
                                    (updated, headers) -> {
                                        toast(R.string.reservation_changed);
                                        selectReservation(updated);
                                    }, error -> {}));
                })
                .setNegativeButton(R.string.reservation_close, null)
                .show();
    }

    private void selectCancelTarget() {
        ReservationDto reservation = selected;
        confirm(R.string.reservation_cancel_question, R.string.reservation_cancel_button, () ->
                request(api.cancelReservation(reservation.reservationId), (result, headers) -> {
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

    private void confirm(String question, int action, Runnable callback) {
        new MaterialAlertDialogBuilder(this)
                .setMessage(question)
                .setNegativeButton(R.string.reservation_close, null)
                .setPositiveButton(action, (dialog, which) -> callback.run())
                .show();
    }

    private void toast(int text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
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

    private <T> void request(Call<T> call, BiConsumer<T, Headers> success, Consumer<ErrorResponse.Error> error) {
        if (pending != null) {
            return;
        }
        pending = call;
        setLoading(true);
        call.enqueue(new Callback<T>() {
            private Headers headers;
            private final ApiCallback<T> common = new ApiCallback<T>(ReservationView.this) {
                @Override
                public void onComplete() {
                    pending = null;
                    setLoading(false);
                }

                @Override
                public void onSuccess(T body) {
                    success.accept(body, headers);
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
                    headers = response.headers();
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
