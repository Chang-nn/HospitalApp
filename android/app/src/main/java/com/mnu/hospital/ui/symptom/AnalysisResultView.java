// 담당: 고영창 ② | AnalysisResultView — 빈 자리
// 추천 진료과 표시 → ScheduleView 로 Extras.DEPARTMENT_ID(long) 전달
package com.mnu.hospital.ui.symptom;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;

public class AnalysisResultView extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analysis_result);
        setTitle(R.string.title_analysis_result);
    }
}
