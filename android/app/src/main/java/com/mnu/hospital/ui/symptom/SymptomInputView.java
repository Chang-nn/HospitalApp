// 담당: 고영창 ② | SymptomInputView — 빈 자리
// 증상 입력(글·음성) → 분석 요청 → AnalysisResultView
package com.mnu.hospital.ui.symptom;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;

public class SymptomInputView extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_symptom_input);
        setTitle(R.string.title_symptom_input);
    }
}
