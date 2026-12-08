// 담당: 모두 (공통) | 시작 화면 — 앱을 켜면 처음 보이는 화면
// - 이미 로그인했으면 바로 메뉴(MainActivity)로
// - 아니면 앱 이름·소개와 [로그인] [회원가입] 버튼
package com.mnu.hospital.ui.member;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import com.mnu.hospital.R;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.ui.common.HospitalActivity;

/**
 * 시작 화면. 로그인·가입 화면(MemberView)으로 가는 입구다.
 */
public class StartView extends HospitalActivity {

    /**
     * 쌓인 화면을 모두 닫고 시작 화면을 연다 (로그아웃·탈퇴·로그인 만료 후).
     *
     * @param context 지금 화면
     * @return 시작 화면 Intent
     */
    public static Intent restartIntent(Context context) {
        Intent intent = new Intent(context, StartView.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return intent;
    }

    /** 로그인했으면 메뉴로, 아니면 시작 화면을 보여 준다. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (TokenStore.isLoggedIn()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_start);
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
        findViewById(R.id.btnStartLogin).setOnClickListener(v -> startActivity(MemberView.loginIntent(this, false)));
        findViewById(R.id.btnStartSignUp).setOnClickListener(v -> startActivity(MemberView.loginIntent(this, true)));
    }

    /** 시작 화면에는 홈 버튼을 두지 않는다. */
    @Override
    protected boolean showHomeButton() {
        return false;
    }
}
