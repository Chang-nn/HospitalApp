// 담당: 최비아 ③ | ScheduleView — 빈 자리
// 작업지시서 03 참고. 시작 시 Extras.DEPARTMENT_ID(long) 확인, 시간 선택 후 ReservationView 로 Extras.SLOT_ID(long) 전달
package com.mnu.hospital.ui.schedule;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;

public class ScheduleView extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule);
        setTitle(R.string.title_schedule);
    }
}
