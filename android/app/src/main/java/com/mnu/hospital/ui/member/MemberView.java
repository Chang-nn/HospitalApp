// 담당: 고영창 ① | MemberView — 빈 자리
// 로그인·가입·탈퇴. 로그인 성공 시 TokenStore.save() 후 MainActivity
package com.mnu.hospital.ui.member;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;
import com.mnu.hospital.api.TokenStore;

public class MemberView extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (TokenStore.isLoggedIn()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_member);
        setTitle(R.string.title_member);
    }
}
