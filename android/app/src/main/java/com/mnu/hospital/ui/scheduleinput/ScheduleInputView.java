// 담당: 박세진 ⑤ | ScheduleInputView — 빈 자리
// 작업지시서 05 참고. DOCTOR 는 TokenStore.getDoctorId(), ADMIN 은 의료진 번호 입력
package com.mnu.hospital.ui.scheduleinput;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;

public class ScheduleInputView extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule_input);
        setTitle(R.string.title_schedule_input);
    }
}
