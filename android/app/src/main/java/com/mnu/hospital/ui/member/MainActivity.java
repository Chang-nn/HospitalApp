// 담당: 고영창 ① | 로그인 후 메뉴 (공통 계약 13장)
// 증상 입력 / 일정 조회 / 내 예약 / (DOCTOR·ADMIN) 일정 입력 / 로그아웃 / 회원 탈퇴
package com.mnu.hospital.ui.member;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.api.dto.MemberRole;
import com.mnu.hospital.ui.reservation.ReservationView;
import com.mnu.hospital.ui.schedule.ScheduleView;
import com.mnu.hospital.ui.scheduleinput.ScheduleInputView;
import com.mnu.hospital.ui.symptom.SymptomInputView;

/**
 * 로그인 후 첫 화면(메뉴). 로그인하지 않았으면 바로 로그인 화면으로 보낸다.
 * 일정 입력 메뉴는 의료진·관리자에게만 보인다.
 */
public class MainActivity extends AppCompatActivity {
    /** 메뉴 카드와 역할 표시를 준비한다. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!TokenStore.isLoggedIn()) {
            openLogin();
            return;
        }
        setContentView(R.layout.activity_main);
        setTitle(R.string.title_main);

        View symptom = findViewById(R.id.btnMenuSymptom);
        View schedule = menuCard(R.id.btnMenuSchedule, R.string.menu_schedule, R.string.menu_schedule_desc);
        View reservation = menuCard(R.id.btnMenuReservation, R.string.menu_reservation, R.string.menu_reservation_desc);
        View scheduleInput = menuCard(R.id.btnMenuScheduleInput, R.string.menu_schedule_input, R.string.menu_schedule_input_desc);
        Button logout = findViewById(R.id.btnMenuLogout);
        Button withdraw = findViewById(R.id.btnMenuWithdraw);

        symptom.setOnClickListener(v -> startActivity(new Intent(this, SymptomInputView.class)));
        schedule.setOnClickListener(v -> startActivity(new Intent(this, ScheduleView.class)));
        reservation.setOnClickListener(v -> startActivity(new Intent(this, ReservationView.class)));
        scheduleInput.setOnClickListener(v -> startActivity(new Intent(this, ScheduleInputView.class)));

        MemberRole role = TokenStore.getRole();
        boolean staff = role == MemberRole.DOCTOR || role == MemberRole.ADMIN;
        scheduleInput.setVisibility(staff ? View.VISIBLE : View.GONE);
        TextView roleText = findViewById(R.id.textMainRole);
        roleText.setText(role == MemberRole.DOCTOR ? R.string.main_role_doctor
                : role == MemberRole.ADMIN ? R.string.main_role_admin : R.string.main_role_user);

        logout.setOnClickListener(v -> {
            TokenStore.clear();
            openLogin();
        });
        withdraw.setOnClickListener(v -> startActivity(MemberView.withdrawIntent(this)));
    }

    /** 메뉴 카드(item_main_menu)에 제목·설명을 채운다. */
    private View menuCard(int id, int titleRes, int descRes) {
        View card = findViewById(id);
        ((TextView) card.findViewById(R.id.textMenuTitle)).setText(titleRes);
        ((TextView) card.findViewById(R.id.textMenuDesc)).setText(descRes);
        return card;
    }

    /** 뒤로 가기로 메뉴에 돌아오지 않도록 기존 화면을 모두 닫고 로그인 화면을 연다. */
    private void openLogin() {
        Intent intent = new Intent(this, MemberView.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
