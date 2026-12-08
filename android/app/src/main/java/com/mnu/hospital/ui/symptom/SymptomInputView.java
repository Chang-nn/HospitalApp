// 담당: 고영창 ② | 증상 입력 화면 (클래스 다이어그램 SymptomInputView)
// - 글로 입력하거나, 음성 입력(기기의 음성 인식 화면)으로 받은 문장을 입력창에 넣는다 → 고칠 수 있다
// - 확인: 서버와 같은 규칙(공백 제외 2자 이상, 500자 이하)으로 먼저 검사 → 분석 요청 → AnalysisResultView
// - 증상 문장은 저장하지 않는다 (화면 사이에는 분석 결과만 넘긴다)
package com.mnu.hospital.ui.symptom;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputLayout;

import com.mnu.hospital.R;
import com.mnu.hospital.api.ApiCallback;
import com.mnu.hospital.api.ApiClient;
import com.mnu.hospital.api.SymptomApi;
import com.mnu.hospital.api.dto.AnalysisResultDto;
import com.mnu.hospital.api.dto.InputType;
import com.mnu.hospital.api.dto.SymptomInputDto;
import com.mnu.hospital.ui.common.HospitalActivity;
import com.mnu.hospital.ui.common.Notice;

import java.util.ArrayList;
import java.util.Locale;

public class SymptomInputView extends HospitalActivity {
    private final SymptomApi api = ApiClient.create(SymptomApi.class);

    private InputType inputType = InputType.TEXT;
    private EditText etSymptom;
    private Button btnVoice;
    private Button btnConfirm;
    private TextInputLayout layoutSymptom;
    private ProgressBar progress;
    private boolean settingVoiceText;

    private final ActivityResultLauncher<Intent> voiceLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::convertSpeechToText);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_symptom_input);
        setTitle(R.string.title_symptom_input);

        etSymptom = findViewById(R.id.etSymptom);
        btnVoice = findViewById(R.id.btnVoice);
        btnConfirm = findViewById(R.id.btnConfirm);
        layoutSymptom = findViewById(R.id.layoutSymptom);
        progress = findViewById(R.id.progressSymptom);

        etSymptom.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                inputSymptom(s.toString());
            }
        });
        setupQuickWords();
        btnVoice.setOnClickListener(v -> startVoiceInput());
        btnConfirm.setOnClickListener(v -> confirmSymptom());
        inputSymptom("");
    }

    /** 자주 쓰는 증상 칩을 만든다. 누르면 입력칸 끝에 쉼표로 붙인다 ({@link SymptomValidator#appendKeyword}). */
    private void setupQuickWords() {
        ChipGroup group = findViewById(R.id.chipsSymptom);
        for (String word : getResources().getStringArray(R.array.symptom_quick_words)) {
            Chip chip = new Chip(this, null, com.google.android.material.R.attr.chipStyle);
            chip.setText(word);
            chip.setCheckable(false);
            chip.setChipBackgroundColorResource(R.color.surface);
            chip.setChipStrokeColorResource(R.color.outline);
            chip.setChipStrokeWidth(getResources().getDisplayMetrics().density);
            chip.setTextColor(getColor(R.color.text_primary));
            chip.setOnClickListener(v -> {
                String merged = SymptomValidator.appendKeyword(etSymptom.getText().toString(), word);
                etSymptom.setText(merged);
                etSymptom.setSelection(merged.length());
            });
            group.addView(chip);
        }
    }

    /** 글 입력 — 오류 표시를 지운다 (글자 수는 입력칸 아래에 자동 표시). 입력창을 다 지우면 다시 글 입력으로 본다. */
    private void inputSymptom(String text) {
        layoutSymptom.setError(null);
        if (!settingVoiceText && text.trim().isEmpty()) {
            inputType = InputType.TEXT;
        }
    }

    /** 음성 입력 시작 — 기기의 음성 인식 화면을 연다 (앱에 마이크 권한이 없어도 된다). */
    private void startVoiceInput() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.KOREA.toLanguageTag())
                .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.symptom_voice_prompt));
        try {
            voiceLauncher.launch(intent);
        } catch (ActivityNotFoundException e) {
            toast(R.string.symptom_voice_unavailable);
        }
    }

    /** 음성 인식 결과 → 입력창 (사용자가 확인하고 고칠 수 있다). */
    private void convertSpeechToText(ActivityResult result) {
        if (result.getResultCode() != RESULT_OK || result.getData() == null) {
            return;
        }
        ArrayList<String> texts = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (texts == null || texts.isEmpty() || texts.get(0).trim().isEmpty()) {
            toast(R.string.symptom_voice_empty);
            return;
        }
        String merged = SymptomValidator.appendSpoken(etSymptom.getText().toString(), texts.get(0));
        settingVoiceText = true;
        etSymptom.setText(merged);
        etSymptom.setSelection(merged.length());
        settingVoiceText = false;
        inputType = InputType.VOICE;
    }

    /** 증상 확정 → 분석 요청 (검사 규칙: {@link SymptomValidator}) */
    private void confirmSymptom() {
        String text = SymptomValidator.normalize(etSymptom.getText().toString());
        switch (SymptomValidator.validate(text)) {
            case TOO_SHORT:
                layoutSymptom.setError(getString(R.string.symptom_error_too_short));
                return;
            case TOO_LONG:
                layoutSymptom.setError(getString(R.string.symptom_error_too_long));
                return;
            default:
                break;
        }
        setLoading(true);
        api.analyze(new SymptomInputDto(inputType, text)).enqueue(new ApiCallback<AnalysisResultDto>(this) {
            @Override
            public void onSuccess(AnalysisResultDto body) {
                startActivity(AnalysisResultView.intent(SymptomInputView.this, body));
            }

            @Override
            public void onComplete() {
                setLoading(false);
            }
        });
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnConfirm.setEnabled(!loading);
        btnVoice.setEnabled(!loading);
        etSymptom.setEnabled(!loading);
    }

    private void toast(int resId) {
        Notice.show(this, resId);
    }
}
