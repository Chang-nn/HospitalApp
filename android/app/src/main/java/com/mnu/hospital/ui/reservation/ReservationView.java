// 담당: 이동은 ④ | ReservationView — 빈 자리
// 작업지시서 04 참고. Extras.SLOT_ID(long)가 있으면 예약 확정, 없으면 내 예약 목록
package com.mnu.hospital.ui.reservation;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;

public class ReservationView extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reservation);
        setTitle(R.string.title_reservation);
    }
}
