// 담당: 고영창 ② | 추천 결과 화면 (클래스 다이어그램 AnalysisResultView)
// - SUCCESS: 추천 진료과(1~3개)와 이유. 진료과를 골라 ScheduleView 로 Extras.DEPARTMENT_ID(long) 전달
// - FAILED·TIMEOUT: 안내 문장 + "진료과 직접 선택"(Extras 없이 ScheduleView)
// - 모양은 공통 스타일(styles.xml): 추천 진료과는 고르는 카드(Widget.Hospital.Card.Choice)
// - emergency: 맨 위에 응급 안내와 119 전화 버튼 (전화 앱에 번호만 채운다)
package com.mnu.hospital.ui.symptom;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.gson.Gson;
import com.mnu.hospital.R;
import com.mnu.hospital.api.Extras;
import com.mnu.hospital.api.dto.AnalysisResultDto;
import com.mnu.hospital.api.dto.AnalysisStatus;
import com.mnu.hospital.api.dto.DepartmentDto;
import com.mnu.hospital.ui.common.HospitalActivity;
import com.mnu.hospital.ui.schedule.ScheduleView;

import java.util.ArrayList;
import java.util.List;

public class AnalysisResultView extends HospitalActivity {
    /** SymptomInputView → 이 화면: 분석 결과(JSON). 증상 문장은 넘기지 않는다. */
    private static final String EXTRA_RESULT = "analysisResult";
    private static final String STATE_SELECTED = "selectedDepartmentId";

    private long selectedDepartmentId = -1;
    private RecyclerView rvDepartments;
    private TextView tvReason;
    private TextView textHeadline;
    private Button btnOpenSchedule;
    private final DepartmentAdapter adapter = new DepartmentAdapter();

    public static Intent intent(Context context, AnalysisResultDto result) {
        return new Intent(context, AnalysisResultView.class)
                .putExtra(EXTRA_RESULT, new Gson().toJson(result));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analysis_result);
        setTitle(R.string.title_analysis_result);

        rvDepartments = findViewById(R.id.rvDepartments);
        tvReason = findViewById(R.id.tvReason);
        textHeadline = findViewById(R.id.textResultHeadline);
        btnOpenSchedule = findViewById(R.id.btnOpenSchedule);
        rvDepartments.setLayoutManager(new LinearLayoutManager(this));
        rvDepartments.setAdapter(adapter);

        btnOpenSchedule.setOnClickListener(v -> openScheduleView(selectedDepartmentId));
        findViewById(R.id.btnChooseMyself).setOnClickListener(v -> openScheduleView(-1));
        findViewById(R.id.btnRetry).setOnClickListener(v -> finish());
        findViewById(R.id.btnCall119).setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:119"))));

        AnalysisResultDto result = new Gson().fromJson(getIntent().getStringExtra(EXTRA_RESULT), AnalysisResultDto.class);
        if (savedInstanceState != null) {
            selectedDepartmentId = savedInstanceState.getLong(STATE_SELECTED, -1);
        }
        if (result == null) {
            showAnalysisFailure(null);
            return;
        }
        findViewById(R.id.layoutEmergency).setVisibility(
                Boolean.TRUE.equals(result.emergency) ? View.VISIBLE : View.GONE);

        boolean hasDepartments = result.departments != null && !result.departments.isEmpty();
        if (result.status == AnalysisStatus.SUCCESS && hasDepartments) {
            showAnalysisResult(result);
        } else if (result.status == AnalysisStatus.TIMEOUT) {
            showTimeout(result.reason);
        } else {
            showAnalysisFailure(result.reason);
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_SELECTED, selectedDepartmentId);
    }

    /** 분석 성공 — 이유와 추천 진료과 목록 (처음에는 1순위를 골라 둔다). */
    private void showAnalysisResult(AnalysisResultDto result) {
        tvReason.setText(result.reason);
        adapter.setItems(result.departments);
        boolean kept = false;
        for (DepartmentDto d : result.departments) {
            if (d.departmentId != null && d.departmentId == selectedDepartmentId) {
                kept = true;
            }
        }
        DepartmentDto first = result.departments.get(0);
        selectDepartment(kept || first.departmentId == null ? selectedDepartmentId : first.departmentId);
    }

    /** 진료과 선택 */
    private void selectDepartment(long departmentId) {
        selectedDepartmentId = departmentId;
        adapter.setSelected(departmentId);
        btnOpenSchedule.setEnabled(departmentId > 0);
    }

    /** 분석 실패 — 진료과 직접 선택으로 안내 */
    private void showAnalysisFailure(String reason) {
        showNoResult(R.string.analysis_headline_failed, reason != null ? reason : getString(R.string.analysis_failed));
    }

    /** 시간 초과 — 진료과 직접 선택으로 안내 */
    private void showTimeout(String reason) {
        showNoResult(R.string.analysis_headline_timeout, reason != null ? reason : getString(R.string.analysis_timeout));
    }

    private void showNoResult(int headlineRes, String message) {
        textHeadline.setText(headlineRes);
        tvReason.setText(message);
        findViewById(R.id.textDepartmentsLabel).setVisibility(View.GONE);
        rvDepartments.setVisibility(View.GONE);
        btnOpenSchedule.setVisibility(View.GONE);
    }

    /** 일정 조회 화면(③)으로. departmentId 가 없으면(-1) 진료과 직접 선택. */
    private void openScheduleView(long departmentId) {
        Intent intent = new Intent(this, ScheduleView.class);
        if (departmentId > 0) {
            intent.putExtra(Extras.DEPARTMENT_ID, departmentId);
        }
        startActivity(intent);
    }

    // ---- 추천 진료과 목록 ----
    private class DepartmentAdapter extends RecyclerView.Adapter<DepartmentAdapter.Holder> {
        private final List<DepartmentDto> items = new ArrayList<>();
        private long selectedId = -1;

        void setItems(List<DepartmentDto> departments) {
            items.clear();
            items.addAll(departments);
            notifyDataSetChanged();
        }

        void setSelected(long departmentId) {
            selectedId = departmentId;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_analysis_result_department, parent, false);
            return new Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            DepartmentDto d = items.get(position);
            long id = d.departmentId != null ? d.departmentId : -1;
            holder.name.setText(d.name);
            holder.rank.setText(getString(R.string.analysis_rank, position + 1));
            holder.card.setChecked(id == selectedId);
            holder.card.setOnClickListener(v -> selectDepartment(id));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final TextView name;
            final TextView rank;

            Holder(View view) {
                super(view);
                card = (MaterialCardView) view;
                name = view.findViewById(R.id.textDepartmentName);
                rank = view.findViewById(R.id.textDepartmentRank);
            }
        }
    }
}
