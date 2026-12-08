// 담당: 고영창 (공통) | 모든 화면의 바탕 화면 클래스
// - 상단 바 오른쪽 홈 버튼: 누르면 메뉴(MainActivity)로 바로 돌아간다 (로그인했을 때만 보인다)
// - 앱 알림(Notice): 앞 화면이 닫히면서 남긴 알림을 이 화면에서 이어 보여 준다
// 화면 클래스는 AppCompatActivity 대신 이 클래스를 상속한다.
package com.mnu.hospital.ui.common;

import android.content.Intent;
import android.view.Menu;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.mnu.hospital.R;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.ui.member.MainActivity;

/**
 * 모든 화면이 상속하는 바탕 Activity. 홈 버튼과 앱 알림 이어 보이기를 맡는다.
 */
public abstract class HospitalActivity extends AppCompatActivity {

    /**
     * 상단 바에 홈 버튼을 보일지 정한다. 기본은 로그인한 상태일 때만 보인다.
     * 메뉴 화면처럼 홈 자체인 화면은 false 를 돌려주도록 재정의한다.
     *
     * @return 홈 버튼을 보이면 true
     */
    protected boolean showHomeButton() {
        return TokenStore.isLoggedIn();
    }

    /** 홈 버튼을 상단 바에 붙인다. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (showHomeButton()) {
            getMenuInflater().inflate(R.menu.menu_home, menu);
        }
        return super.onCreateOptionsMenu(menu);
    }

    /** 홈 버튼을 누르면 {@link #goHome()} */
    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_home) {
            goHome();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** 메뉴 화면 위에 쌓인 화면을 모두 닫고 메뉴로 돌아간다. */
    protected void goHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    /** 앞 화면이 남긴 알림이 있으면 보여 준다. */
    @Override
    protected void onResume() {
        super.onResume();
        Notice.showPending(this);
    }

    /** 이 화면이 닫히지 않고 가려지기만 하면, 이미 보여 준 알림은 넘기지 않는다. */
    @Override
    protected void onPause() {
        Notice.onPause(this);
        super.onPause();
    }
}
