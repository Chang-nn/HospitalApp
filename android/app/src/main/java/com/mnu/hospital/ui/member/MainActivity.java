// 담당: 고영창 ① | 로그인 후 메뉴 (공통 계약 13장)
// 증상 입력 / 일정 조회 / 내 예약 / (DOCTOR·ADMIN) 일정 입력 / 로그아웃 / 회원 탈퇴
package com.mnu.hospital.ui.member;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.api.dto.MemberRole;
import com.mnu.hospital.ui.reservation.ReservationView;
import com.mnu.hospital.ui.schedule.ScheduleView;
import com.mnu.hospital.ui.scheduleinput.ScheduleInputView;
import com.mnu.hospital.ui.symptom.SymptomInputView;

public class MainActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!TokenStore.isLoggedIn()) {
            openLogin();
            return;
        }
        setContentView(R.layout.activity_main);
        setTitle(R.string.title_main);

        Button symptom = findViewById(R.id.btnMenuSymptom);
        Button schedule = findViewById(R.id.btnMenuSchedule);
        Button reservation = findViewById(R.id.btnMenuReservation);
        Button scheduleInput = findViewById(R.id.btnMenuScheduleInput);
        Button logout = findViewById(R.id.btnMenuLogout);
        Button withdraw = findViewById(R.id.btnMenuWithdraw);

        symptom.setOnClickListener(v -> startActivity(new Intent(this, SymptomInputView.class)));
        schedule.setOnClickListener(v -> startActivity(new Intent(this, ScheduleView.class)));
        reservation.setOnClickListener(v -> startActivity(new Intent(this, ReservationView.class)));
        scheduleInput.setOnClickListener(v -> startActivity(new Intent(this, ScheduleInputView.class)));

        MemberRole role = TokenStore.getRole();
        boolean staff = role == MemberRole.DOCTOR || role == MemberRole.ADMIN;
        scheduleInput.setVisibility(staff ? View.VISIBLE : View.GONE);

        logout.setOnClickListener(v -> {
            TokenStore.clear();
            openLogin();
        });
        withdraw.setOnClickListener(v -> startActivity(MemberView.withdrawIntent(this)));
    }

    private void openLogin() {
        Intent intent = new Intent(this, MemberView.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
