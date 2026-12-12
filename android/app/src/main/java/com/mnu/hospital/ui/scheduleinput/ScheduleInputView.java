// 담당: 박세진 ⑤ | 의료진 일정 입력 화면

package com.mnu.hospital.ui.scheduleinput;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.mnu.hospital.R;
import com.mnu.hospital.api.ApiCallback;
import com.mnu.hospital.api.ApiClient;
import com.mnu.hospital.api.DateTimeText;
import com.mnu.hospital.api.ScheduleManageApi;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.api.dto.DepartmentDto;
import com.mnu.hospital.api.dto.DoctorDto;
import com.mnu.hospital.api.dto.MemberRole;
import com.mnu.hospital.api.dto.ScheduleAction;
import com.mnu.hospital.api.dto.SlotStatus;
import com.mnu.hospital.api.dto.TimeSlotDto;
import com.mnu.hospital.ui.common.ConfirmSheet;
import com.mnu.hospital.ui.common.HospitalActivity;
import com.mnu.hospital.ui.common.Notice;
import com.mnu.hospital.ui.common.SelectSheet;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * 의료진 일정 등록·조회·수정·삭제 화면을 담당하는 액티비티.
 * 의료진과 관리자의 접근 상태를 구분하며 ScheduleManageApi를 통해 서버와 통신한다.
 * 입력값 검사는 ScheduleValidator에 위임하고 예약 완료 일정의 변경 버튼을 제한한다.
 */
public class ScheduleInputView extends HospitalActivity {

    /** 날짜 선택 목록에 보일 기간 (오늘부터 며칠) */
    private static final int DATE_RANGE_DAYS = 60;
    /** 시간 선택 간격 (분) */
    private static final int TIME_STEP_MINUTES = 30;
    /** 시작 시간으로 고를 수 있는 가장 이른·늦은 시각 */
    private static final LocalTime FIRST_START = LocalTime.of(8, 0);
    private static final LocalTime LAST_START = LocalTime.of(20, 0);
    /** 한 번에 등록할 수 있는 최대 진료 시간 (ScheduleValidator 와 같다) */
    private static final int MAX_HOURS = 4;

    private ScheduleManageApi api;

    private Long doctorId;
    private Long editingSlotId;

    private LocalDate selectedDate;
    private LocalTime selectedStartTime;
    private LocalTime selectedEndTime;

    private boolean busy = false;
    private boolean doctorLoaded = false;

    private View layoutAdmin;

    private TextInputLayout layoutDoctorId;
    private TextInputEditText editDoctorId;

    private TextView textFormTitle;
    private TextView textEmpty;

    private Button btnDoctorSearch;
    private Button btnDate;
    private Button btnStartTime;
    private Button btnEndTime;
    private Button btnApply;
    private Button btnCancelEdit;
    private Button btnRefresh;

    private ProgressBar progress;
    private LinearLayout recyclerSlots;

    private final List<TimeSlotDto> slots =
            new ArrayList<>();

    /**
     * 화면을 초기화하고 API, 이벤트 및 로그인 역할에 따른 접근 상태를 설정한다.
     * @param savedInstanceState 이전에 저장된 액티비티 상태
     */
    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_schedule_input);
        setTitle(R.string.title_schedule_input);

        api = ApiClient.create(ScheduleManageApi.class);

        bindViews();
        setupRecyclerView();
        setupListeners();
        resetForm();
        setupPermission();
    }

    // ==========================================
    // 1. XML 화면 요소 연결
    // ==========================================

    /**
     * XML 레이아웃의 입력 필드, 버튼, 로딩 표시 및 일정 목록을 연결한다.
     */
    private void bindViews() {

        layoutAdmin =
                findViewById(R.id.layoutScheduleAdmin);

        layoutDoctorId =
                findViewById(R.id.layoutScheduleDoctorId);

        editDoctorId =
                findViewById(R.id.editScheduleDoctorId);

        textFormTitle =
                findViewById(R.id.textScheduleFormTitle);

        textEmpty =
                findViewById(R.id.textScheduleEmpty);

        btnDoctorSearch =
                findViewById(R.id.btnScheduleDoctorSearch);

        btnDate =
                findViewById(R.id.btnScheduleDate);

        btnStartTime =
                findViewById(R.id.btnScheduleStartTime);

        btnEndTime =
                findViewById(R.id.btnScheduleEndTime);

        btnApply =
                findViewById(R.id.btnScheduleApply);

        btnCancelEdit =
                findViewById(R.id.btnScheduleCancelEdit);

        btnRefresh =
                findViewById(R.id.btnScheduleRefresh);

        progress =
                findViewById(R.id.progressScheduleInput);

        recyclerSlots =
                findViewById(R.id.recyclerScheduleSlots);
    }

    /**
     * LinearLayout 기반 일정 목록의 기존 자식 뷰를 제거하여 초기화한다.
     * 메서드 이름은 기존 호출 구조를 유지하기 위해 그대로 사용한다.
     */
    private void setupRecyclerView() {
        recyclerSlots.removeAllViews();
    }

    /**
     * 검색, 날짜 및 시간 선택, 등록·수정, 취소, 새로고침 버튼의 이벤트를 연결한다.
     */
    private void setupListeners() {

        btnDoctorSearch.setOnClickListener(
                v -> pickDoctor()
        );

        btnDate.setOnClickListener(
                v -> showDatePicker()
        );

        btnStartTime.setOnClickListener(
                v -> showTimePicker(true)
        );

        btnEndTime.setOnClickListener(
                v -> showTimePicker(false)
        );

        btnApply.setOnClickListener(
                v -> submitSchedule()
        );

        btnCancelEdit.setOnClickListener(
                v -> resetForm()
        );

        btnRefresh.setOnClickListener(
                v -> requestManageSchedule()
        );
    }

    // ==========================================
    // 2. 의료진 및 관리자 권한 확인
    // ==========================================

    /**
     * 로그인 역할에 따라 의료진 본인의 일정 조회 또는 관리자 검색 화면을 설정한다.
     * 지원하지 않는 역할은 안내 후 화면을 종료한다. 서버의 권한 검사를 대체하지 않는다.
     */
    private void setupPermission() {

        MemberRole role = TokenStore.getRole();

        if (role == MemberRole.DOCTOR) {

            layoutAdmin.setVisibility(View.GONE);

            doctorId = TokenStore.getDoctorId();

            if (doctorId == null || doctorId <= 0) {

                showMessage(
                        R.string.schedule_input_forbidden
                );

                finish();
                return;
            }

            requestManageSchedule();

        } else if (role == MemberRole.ADMIN) {

            layoutAdmin.setVisibility(View.VISIBLE);

            doctorId = null;
            doctorLoaded = false;

            updateControls();

        } else {

            showMessage(
                    R.string.schedule_input_forbidden
            );

            finish();
        }
    }

    // 관리자 전용 의료진 선택
    /**
     * 진료과별 의료진을 모두 불러와 "진료과 · 이름" 목록 시트로 보여 준다.
     * 고르면 그 의료진 번호로 일정을 조회한다 ({@link #searchDoctor()}).
     */
    private void pickDoctor() {

        if (busy) {
            return;
        }

        setBusy(true);

        api.getDepartments().enqueue(new ApiCallback<List<DepartmentDto>>(this) {
            @Override
            public void onSuccess(List<DepartmentDto> departments) {
                List<DoctorDto> doctors = new ArrayList<>();
                loadDoctors(departments == null ? new ArrayList<>() : departments, 0, doctors);
            }

            @Override
            public void onComplete() {
                setBusy(false);
            }
        });
    }

    /**
     * 진료과를 하나씩 차례로 조회해 의료진을 모은 뒤 선택 시트를 띄운다.
     *
     * @param departments 진료과 목록
     * @param index 이번에 조회할 진료과 위치
     * @param doctors 지금까지 모은 의료진
     */
    private void loadDoctors(List<DepartmentDto> departments, int index, List<DoctorDto> doctors) {

        if (index >= departments.size()) {
            showDoctorChoices(doctors);
            return;
        }

        setBusy(true);

        api.getDoctors(departments.get(index).departmentId).enqueue(
                new ApiCallback<List<DoctorDto>>(this) {
                    @Override
                    public void onSuccess(List<DoctorDto> body) {
                        if (body != null) {
                            doctors.addAll(body);
                        }
                        loadDoctors(departments, index + 1, doctors);
                    }

                    @Override
                    public void onComplete() {
                        setBusy(false);
                    }
                });
    }

    /**
     * 모은 의료진을 선택 시트로 보여 주고, 고르면 버튼에 이름을 표시하고 일정을 조회한다.
     *
     * @param doctors 고를 수 있는 의료진 목록
     */
    private void showDoctorChoices(List<DoctorDto> doctors) {

        if (doctors.isEmpty()) {
            showMessage(R.string.schedule_input_doctor_empty);
            return;
        }

        List<String> labels = new ArrayList<>();
        int checked = -1;

        for (int i = 0; i < doctors.size(); i++) {
            DoctorDto doctor = doctors.get(i);
            labels.add(getString(R.string.schedule_input_doctor_choice,
                    doctor.departmentName, doctor.name));
            if (doctorId != null && doctor.doctorId != null
                    && doctor.doctorId.longValue() == doctorId.longValue()) {
                checked = i;
            }
        }

        SelectSheet.show(this, getText(R.string.schedule_input_doctor_label), labels, checked, index -> {
            DoctorDto doctor = doctors.get(index);
            editDoctorId.setText(String.valueOf(doctor.doctorId));
            btnDoctorSearch.setText(labels.get(index));
            searchDoctor();
        });
    }

    /**
     * 관리자가 입력한 의료진 번호가 양의 정수인지 확인하고 해당 일정을 조회한다.
     */
    private void searchDoctor() {

        if (busy) {
            return;
        }

        layoutDoctorId.setError(null);

        String value = editDoctorId.getText() == null
                ? ""
                : editDoctorId.getText()
                .toString().trim();

        long id;

        try {

            id = Long.parseLong(value);

            if (id <= 0) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {

            layoutDoctorId.setError(
                    getString(
                            R.string.schedule_input_doctor_invalid
                    )
            );

            return;
        }

        doctorId = id;
        doctorLoaded = false;

        resetForm();

        slots.clear();
        renderSlots();

        requestManageSchedule();
    }

    /**
     * 조회가 완료된 의료진이 선택되었는지 확인한다.
     * 관리자는 입력한 번호와 실제 조회 대상의 일치 여부도 검사한다.
     * @return 유효한 조회 대상이 선택되어 있으면 true, 그렇지 않으면 false
     */
    private boolean hasSelectedDoctor() {

        if (doctorId == null || !doctorLoaded) {

            showMessage(
                    R.string.schedule_input_select_doctor
            );

            return false;
        }

        // 관리자 입력 번호와 조회 대상이 같은지 확인
        if (TokenStore.getRole() == MemberRole.ADMIN) {

            String value = editDoctorId.getText() == null
                    ? ""
                    : editDoctorId.getText()
                    .toString().trim();

            try {

                if (Long.parseLong(value)
                        != doctorId.longValue()) {

                    showMessage(
                            R.string.schedule_input_select_doctor
                    );

                    return false;
                }

            } catch (NumberFormatException e) {

                showMessage(
                        R.string.schedule_input_select_doctor
                );

                return false;
            }
        }

        return true;
    }

    // ==========================================
    // 3. 날짜 및 시간 선택
    // ==========================================

    /**
     * 한국 시간 기준 오늘부터 60일간의 날짜를 한 줄에 하나씩 세로 목록 시트로 보여 준다.
     */
    private void showDatePicker() {

        if (busy || !hasSelectedDoctor()) {
            return;
        }

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        List<LocalDate> dates = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        int checked = -1;

        for (int i = 0; i < DATE_RANGE_DAYS; i++) {

            LocalDate date = today.plusDays(i);
            dates.add(date);
            labels.add(DateTimeText.date(date.toString()));

            if (date.equals(selectedDate)) {
                checked = i;
            }
        }

        SelectSheet.show(this, getText(R.string.schedule_input_date), labels, checked, index -> {

            selectedDate = dates.get(index);
            updateFormText();
        });
    }

    /**
     * 시작 또는 종료 시간을 30분 간격 세로 목록 시트로 보여 준다.
     * 시작 시간은 08:00~20:00 (오늘이면 지난 시각 제외),
     * 종료 시간은 시작 시간 30분 뒤부터 최대 4시간 뒤까지만 보인다.
     * @param isStart true이면 시작 시간, false이면 종료 시간
     */
    private void showTimePicker(boolean isStart) {

        if (busy || !hasSelectedDoctor()) {
            return;
        }

        if (!isStart && selectedStartTime == null) {

            showMessage(
                    R.string.schedule_input_select_start_first
            );

            return;
        }

        List<LocalTime> times = isStart ? startTimeChoices() : endTimeChoices(selectedStartTime);

        if (times.isEmpty()) {

            showMessage(
                    R.string.schedule_input_no_time_today
            );

            return;
        }

        LocalTime current = isStart ? selectedStartTime : selectedEndTime;
        List<String> labels = new ArrayList<>();
        int checked = -1;

        for (int i = 0; i < times.size(); i++) {

            labels.add(displayTime(times.get(i)));

            if (times.get(i).equals(current)) {
                checked = i;
            }
        }

        int title = isStart ? R.string.schedule_input_start_time : R.string.schedule_input_end_time;

        SelectSheet.show(this, getText(title), labels, checked, index -> {

            LocalTime chosen = times.get(index);

            if (isStart) {

                selectedStartTime = chosen;

                // 종료 시간이 새 시작 시간과 맞지 않으면 30분 뒤로 맞춘다
                if (selectedEndTime == null
                        || !selectedEndTime.isAfter(chosen)
                        || selectedEndTime.isAfter(chosen.plusHours(MAX_HOURS))) {
                    selectedEndTime = chosen.plusMinutes(TIME_STEP_MINUTES);
                }

            } else {
                selectedEndTime = chosen;
            }

            updateFormText();
        });
    }

    /**
     * 시작 시간 후보: 08:00~20:00, 30분 간격. 고른 날짜가 오늘이면 지금 이후 시각만.
     * @return 시작 시간 후보 목록
     */
    private List<LocalTime> startTimeChoices() {

        List<LocalTime> times = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul"));
        boolean today = selectedDate != null && selectedDate.equals(now.toLocalDate());

        for (LocalTime t = FIRST_START; !t.isAfter(LAST_START); t = t.plusMinutes(TIME_STEP_MINUTES)) {

            if (!today || t.isAfter(now.toLocalTime())) {
                times.add(t);
            }
        }

        return times;
    }

    /**
     * 종료 시간 후보: 시작 30분 뒤부터 4시간 뒤까지, 30분 간격 (자정을 넘기지 않는다).
     * @param start 시작 시간
     * @return 종료 시간 후보 목록
     */
    private List<LocalTime> endTimeChoices(LocalTime start) {

        List<LocalTime> times = new ArrayList<>();

        for (int minutes = TIME_STEP_MINUTES; minutes <= MAX_HOURS * 60; minutes += TIME_STEP_MINUTES) {

            LocalTime end = start.plusMinutes(minutes);

            if (!end.isAfter(start)) {
                break;
            }

            times.add(end);
        }

        return times;
    }

    /**
     * 선택한 시간을 공통 날짜·시간 변환 유틸리티로 화면 표시 형식에 맞춘다.
     * @param value 표시할 시간
     * @return 화면 표시용 시간 문자열
     */
    private String displayTime(LocalTime value) {

        LocalDateTime dateTime = LocalDateTime.of(
                LocalDate.of(2000, 1, 1),
                value
        );

        return DateTimeText.time(
                DateTimeText.toServer(dateTime)
        );
    }

    /**
     * 선택된 날짜와 시간을 입력 버튼에 표시하고 미선택 상태에는 안내 문구를 표시한다.
     */
    private void updateFormText() {

        if (selectedDate == null) {

            btnDate.setText(
                    R.string.schedule_input_select_date
            );

        } else {

            btnDate.setText(
                    DateTimeText.date(
                            selectedDate.toString()
                    )
            );
        }

        if (selectedStartTime == null) {

            btnStartTime.setText(
                    R.string.schedule_input_select_time
            );

        } else {

            btnStartTime.setText(
                    displayTime(selectedStartTime)
            );
        }

        if (selectedEndTime == null) {

            btnEndTime.setText(
                    R.string.schedule_input_select_time
            );

        } else {

            btnEndTime.setText(
                    displayTime(selectedEndTime)
            );
        }
    }

    /**
     * 수정 대상과 입력값을 초기화하고 신규 일정 등록 모드로 전환한다.
     */
    private void resetForm() {

        editingSlotId = null;

        selectedDate = null;
        selectedStartTime = null;
        selectedEndTime = null;

        textFormTitle.setText(
                R.string.schedule_input_create_title
        );

        btnApply.setText(
                R.string.schedule_input_add
        );

        btnCancelEdit.setVisibility(View.GONE);

        updateFormText();
        updateControls();
    }

    // ==========================================
    // 4. 기존 의료진 일정 조회
    // ==========================================

    /**
     * 선택된 의료진의 일정을 서버에서 비동기로 조회한다.
     * 정상 응답을 받으면 목록과 빈 목록 안내 및 버튼 상태를 갱신한다.
     */
    private void requestManageSchedule() {

        if (busy) {
            return;
        }

        if (doctorId == null) {

            showMessage(
                    R.string.schedule_input_select_doctor
            );

            return;
        }

        doctorLoaded = false;

        slots.clear();
        renderSlots();

        textEmpty.setVisibility(View.GONE);

        setBusy(true);

        api.getExistingSlots(doctorId).enqueue(

                new ApiCallback<List<TimeSlotDto>>(this) {

                    @Override
                    public void onComplete() {
                        setBusy(false);
                    }

                    @Override
                    public void onSuccess(
                            List<TimeSlotDto> body
                    ) {

                        if (body == null) {

                            showMessage(
                                    R.string.schedule_input_failed
                            );

                            return;
                        }

                        doctorLoaded = true;

                        slots.clear();
                        slots.addAll(body);

                        renderSlots();

                        textEmpty.setVisibility(
                                slots.isEmpty()
                                        ? View.VISIBLE
                                        : View.GONE
                        );

                        updateControls();
                    }
                }
        );
    }

    // ==========================================
    // 5. 일정 입력값 검사 및 등록·수정
    // ==========================================

    /**
     * 사용자가 입력한 진료 일정의 유효성을 검사하고
     * 일정 등록 또는 수정 요청을 서버로 전달한다.
     *
     * 시간 검사는 ScheduleValidator를 사용하며,
     * 해당 검증 로직은 JUnit 단위 테스트로 검증한다.
     */
    private void submitSchedule() {

        if (busy || !hasSelectedDoctor()) {
            return;
        }

        LocalDateTime start = null;
        LocalDateTime end = null;

        // 입력된 날짜 및 시작 시간 변환
        if (selectedDate != null && selectedStartTime != null) {
            start = LocalDateTime.of(
                    selectedDate,
                    selectedStartTime
            );
        }

        // 입력된 날짜 및 종료 시간 변환
        if (selectedDate != null && selectedEndTime != null) {
            end = LocalDateTime.of(
                    selectedDate,
                    selectedEndTime
            );
        }

        // 공통 일정 검증 클래스 호출
        ScheduleValidator.Result result =
                ScheduleValidator.validate(
                        start,
                        end,
                        LocalDateTime.now(
                                ZoneId.of("Asia/Seoul")
                        )
                );

        // 검사 결과에 따른 오류 안내
        switch (result) {

            case MISSING_INPUT:
                showMessage(
                        R.string.schedule_input_required
                );
                return;

            case INVALID_ORDER:
                showMessage(
                        R.string.schedule_input_invalid_order
                );
                return;

            case DIFFERENT_DATE:
                showMessage(
                        R.string.schedule_input_guide
                );
                return;

            case INVALID_DURATION:
                showMessage(
                        R.string.schedule_input_invalid_duration
                );
                return;

            case PAST_TIME:
                showMessage(
                        R.string.schedule_input_invalid_past
                );
                return;

            case VALID:
                break;
        }

        // 서버로 전달할 일정 정보 생성
        TimeSlotDto slot = new TimeSlotDto();

        slot.startAt = DateTimeText.toServer(start);
        slot.endAt = DateTimeText.toServer(end);

        ScheduleAction action;

        // 일정 추가와 수정 구분
        if (editingSlotId == null) {

            action = ScheduleAction.CREATE;

        } else {

            action = ScheduleAction.UPDATE;
            slot.slotId = editingSlotId;
        }

        requestApplySchedule(action, slot);
    }

    // ==========================================
    // 6. 일정 수정
    // ==========================================

    /**
     * 예약 완료 상태가 아닌 일정의 기존 값을 입력 영역에 불러오고 수정 모드로 전환한다.
     * @param slot 수정할 일정 정보
     */
    private void beginEdit(TimeSlotDto slot) {

        if (busy || !hasSelectedDoctor()) {
            return;
        }

        if (slot.status == SlotStatus.BOOKED) {

            showMessage(
                    R.string.schedule_input_booked_guide
            );

            return;
        }

        try {

            LocalDateTime start =
                    LocalDateTime.parse(slot.startAt);

            LocalDateTime end =
                    LocalDateTime.parse(slot.endAt);

            editingSlotId = slot.slotId;

            selectedDate = start.toLocalDate();
            selectedStartTime = start.toLocalTime();
            selectedEndTime = end.toLocalTime();

        } catch (RuntimeException e) {

            resetForm();

            showMessage(
                    R.string.schedule_input_failed
            );

            return;
        }

        textFormTitle.setText(
                R.string.schedule_input_update_title
        );

        btnApply.setText(
                R.string.schedule_input_update
        );

        btnCancelEdit.setVisibility(View.VISIBLE);

        updateFormText();

        // 수정할 때 화면 위쪽 입력 영역으로 이동
        View parent = (View) textFormTitle.getParent();

        while (parent != null) {

            if (parent instanceof android.widget.ScrollView) {

                android.widget.ScrollView scroll =
                        (android.widget.ScrollView) parent;

                scroll.post(
                        () -> scroll.smoothScrollTo(0, 0)
                );

                break;
            }

            parent = parent.getParent() instanceof View
                    ? (View) parent.getParent()
                    : null;
        }
    }

    // ==========================================
    // 7. 일정 삭제
    // ==========================================

    /**
     * 예약 완료 상태를 확인하고 삭제 확인 시트를 표시한다.
     * 사용자가 확인한 경우 해당 일정 번호로 삭제 요청을 전달한다.
     * @param slot 삭제할 일정 정보
     */
    private void confirmDelete(TimeSlotDto slot) {

        if (busy || !hasSelectedDoctor()) {
            return;
        }

        if (slot.status == SlotStatus.BOOKED) {

            showMessage(
                    R.string.schedule_input_booked_guide
            );

            return;
        }

        new ConfirmSheet(this)
                .title(R.string.schedule_input_delete_title)
                .message(getString(R.string.schedule_input_delete_message,
                        getString(R.string.schedule_input_time_range,
                                DateTimeText.dateTime(slot.startAt), DateTimeText.time(slot.endAt))))
                .confirm(R.string.schedule_input_delete, true)
                .onConfirm(input -> {

                    TimeSlotDto target =
                            new TimeSlotDto();

                    target.slotId = slot.slotId;

                    requestApplySchedule(
                            ScheduleAction.DELETE,
                            target
                    );
                })
                .show();
    }

    // ==========================================
    // 8. 서버에 일정 변경 요청
    // ==========================================

    /**
     * 등록·수정·삭제 요청을 서버로 비동기 전송한다.
     * 성공 응답을 받으면 안내 문구를 표시하고 일정 목록을 다시 조회한다.
     * @param action 일정 변경 유형
     * @param slot 서버에 전달할 일정 정보
     */
    private void requestApplySchedule(
            ScheduleAction action,
            TimeSlotDto slot
    ) {

        if (busy || !hasSelectedDoctor()) {
            return;
        }

        ScheduleManageApi.ScheduleRequest request =
                new ScheduleManageApi.ScheduleRequest(
                        action.name(),
                        slot
                );

        setBusy(true);

        api.applySchedule(
                doctorId,
                request
        ).enqueue(

                new ApiCallback
                        <ScheduleManageApi.SuccessResponse>(
                        this
                ) {

                    @Override
                    public void onComplete() {

                        setBusy(false);
                    }

                    @Override
                    public void onSuccess(
                            ScheduleManageApi.SuccessResponse body
                    ) {

                        if (body == null || !body.success) {

                            showMessage(
                                    R.string.schedule_input_failed
                            );

                            return;
                        }

                        switch (action) {

                            case CREATE:

                                showMessage(
                                        R.string.schedule_input_create_success
                                );

                                break;

                            case UPDATE:

                                showMessage(
                                        R.string.schedule_input_update_success
                                );

                                break;

                            case DELETE:

                                showMessage(
                                        R.string.schedule_input_delete_success
                                );

                                break;
                        }

                        resetForm();

                        // 변경된 일정 목록을 다시 불러온다.
                        requestManageSchedule();
                    }
                }
        );
    }

    // ==========================================
    // 9. 로딩 및 버튼 상태 관리
    // ==========================================

    /**
     * 서버 요청 처리 상태에 따라 로딩 표시와 입력 및 목록 버튼 상태를 갱신한다.
     * @param value true이면 처리 중, false이면 처리 종료
     */
    private void setBusy(boolean value) {

        busy = value;

        progress.setVisibility(
                busy ? View.VISIBLE : View.GONE
        );

        updateControls();

        renderSlots();
    }

    /**
     * 요청 처리 여부와 의료진 조회 상태에 따라 각 입력 및 검색 버튼을 제어한다.
     */
    private void updateControls() {

        boolean enabled =
                !busy && doctorId != null && doctorLoaded;

        btnDate.setEnabled(enabled);
        btnStartTime.setEnabled(enabled);
        btnEndTime.setEnabled(enabled);
        btnApply.setEnabled(enabled);
        btnCancelEdit.setEnabled(!busy);

        btnRefresh.setEnabled(
                !busy && doctorId != null
        );

        btnDoctorSearch.setEnabled(!busy);
        editDoctorId.setEnabled(!busy);
    }

    /**
     * 문자열 리소스에 해당하는 짧은 안내 메시지를 표시한다.
     * @param resourceId 표시할 문자열 리소스 ID
     */
    private void showMessage(int resourceId) {

        Notice.show(this, resourceId);
    }

    // ==========================================
    // 10. 진료 일정 목록 표시
    // ==========================================

    /**
     * 서버에서 조회한 일정을 LinearLayout에 순서대로 표시한다.
     * 예약 완료 일정은 수정·삭제 버튼을 숨기고 보호 안내를 표시한다.
     * 목록은 외부 ScrollView에서 함께 스크롤되도록 구성한다.
     */
    private void renderSlots() {

        recyclerSlots.removeAllViews();

        for (TimeSlotDto slot : slots) {

            View item = LayoutInflater
                    .from(this)
                    .inflate(
                            R.layout.item_schedule_input_slot,
                            recyclerSlots,
                            false
                    );

            TextView textDate = item.findViewById(
                    R.id.textScheduleSlotDate
            );

            TextView textTime = item.findViewById(
                    R.id.textScheduleSlotTime
            );

            TextView textAvailable = item.findViewById(
                    R.id.textScheduleSlotAvailable
            );

            TextView textBooked = item.findViewById(
                    R.id.textScheduleSlotBooked
            );

            TextView textProtected = item.findViewById(
                    R.id.textScheduleSlotProtected
            );

            View layoutActions = item.findViewById(
                    R.id.layoutScheduleSlotActions
            );

            Button btnEdit = item.findViewById(
                    R.id.btnScheduleSlotEdit
            );

            Button btnDelete = item.findViewById(
                    R.id.btnScheduleSlotDelete
            );

            textDate.setText(
                    DateTimeText.dateTime(slot.startAt)
            );

            textTime.setText(
                    getString(
                            R.string.schedule_input_time_range,
                            DateTimeText.time(slot.startAt),
                            DateTimeText.time(slot.endAt)
                    )
            );

            boolean booked =
                    slot.status == SlotStatus.BOOKED;

            textAvailable.setVisibility(
                    booked ? View.GONE : View.VISIBLE
            );

            textBooked.setVisibility(
                    booked ? View.VISIBLE : View.GONE
            );

            textProtected.setVisibility(
                    booked ? View.VISIBLE : View.GONE
            );

            layoutActions.setVisibility(
                    booked ? View.GONE : View.VISIBLE
            );

            btnEdit.setEnabled(
                    !busy && doctorLoaded && !booked
            );

            btnDelete.setEnabled(
                    !busy && doctorLoaded && !booked
            );

            btnEdit.setOnClickListener(
                    v -> beginEdit(slot)
            );

            btnDelete.setOnClickListener(
                    v -> confirmDelete(slot)
            );

            recyclerSlots.addView(item);
        }
    }

}
