// 담당: 고영창 ① | 회원 화면 — 로그인·가입·탈퇴 (클래스 다이어그램 MemberView)
// - 로그인 성공: TokenStore.save() → MainActivity
// - 가입 성공: 로그인 모드로 돌아가 아이디를 채워 둔다
// - 탈퇴: 메뉴에서 EXTRA_WITHDRAW 로 들어오면 비밀번호 확인창 → 탈퇴 → 로그인 화면
package com.mnu.hospital.ui.member;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputLayout;

import com.mnu.hospital.R;
import com.mnu.hospital.api.ApiCallback;
import com.mnu.hospital.api.ApiClient;
import com.mnu.hospital.api.ApiErrorParser;
import com.mnu.hospital.api.MemberApi;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.api.dto.LoginResultDto;
import com.mnu.hospital.api.dto.SuccessResponse;

import java.util.regex.Pattern;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MemberView extends AppCompatActivity {
    /** 메뉴(MainActivity)에서 탈퇴를 고르면 true 로 넘긴다. */
    public static final String EXTRA_WITHDRAW = "withdraw";

    private static final Pattern LOGIN_ID = Pattern.compile("[A-Za-z0-9_]{4,20}");
    private static final int PASSWORD_MIN = 8;
    private static final int PASSWORD_MAX = 64;

    private final MemberApi api = ApiClient.create(MemberApi.class);

    private EditText editLoginId;
    private EditText editPassword;
    private EditText editPasswordConfirm;
    private TextInputLayout layoutLoginId;
    private TextInputLayout layoutPassword;
    private TextInputLayout layoutPasswordConfirm;
    private TextView textTitle;
    private TextView textSubtitle;
    private Button btnSubmit;
    private Button btnToggleMode;
    private ProgressBar progress;
    private boolean signUpMode;

    public static Intent withdrawIntent(Context context) {
        return new Intent(context, MemberView.class).putExtra(EXTRA_WITHDRAW, true);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean withdraw = getIntent().getBooleanExtra(EXTRA_WITHDRAW, false);
        if (TokenStore.isLoggedIn() && !withdraw) {
            openMenu();
            return;
        }
        setContentView(R.layout.activity_member);
        setTitle(R.string.title_member);

        textTitle = findViewById(R.id.textMemberTitle);
        textSubtitle = findViewById(R.id.textMemberSubtitle);
        layoutLoginId = findViewById(R.id.layoutLoginId);
        layoutPassword = findViewById(R.id.layoutPassword);
        layoutPasswordConfirm = findViewById(R.id.layoutPasswordConfirm);
        editLoginId = findViewById(R.id.editLoginId);
        editPassword = findViewById(R.id.editPassword);
        editPasswordConfirm = findViewById(R.id.editPasswordConfirm);
        btnSubmit = findViewById(R.id.btnMemberSubmit);
        btnToggleMode = findViewById(R.id.btnMemberToggleMode);
        progress = findViewById(R.id.progressMember);

        btnSubmit.setOnClickListener(v -> {
            if (signUpMode) {
                requestSignUp();
            } else {
                requestLogin();
            }
        });
        btnToggleMode.setOnClickListener(v -> setSignUpMode(!signUpMode));
        setSignUpMode(false);

        if (withdraw) {
            selectWithdrawal();
        }
    }

    /** 로그인 요청 */
    private void requestLogin() {
        String loginId = editLoginId.getText().toString().trim();
        String password = editPassword.getText().toString();
        if (loginId.isEmpty() || password.isEmpty()) {
            toast(R.string.member_error_empty);
            return;
        }
        setLoading(true);
        api.login(new MemberApi.Credentials(loginId, password)).enqueue(new ApiCallback<LoginResultDto>(this) {
            @Override
            public void onSuccess(LoginResultDto body) {
                TokenStore.save(body);
                openMenu();
            }

            @Override
            public void onComplete() {
                setLoading(false);
            }
        });
    }

    /** 가입 요청 (서버와 같은 규칙으로 먼저 확인한다) */
    private void requestSignUp() {
        String loginId = editLoginId.getText().toString().trim();
        String password = editPassword.getText().toString();
        String confirm = editPasswordConfirm.getText().toString();
        clearErrors();
        if (!LOGIN_ID.matcher(loginId).matches()) {
            layoutLoginId.setError(getString(R.string.member_error_login_id));
            return;
        }
        if (password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            layoutPassword.setError(getString(R.string.member_error_password));
            return;
        }
        if (!password.equals(confirm)) {
            layoutPasswordConfirm.setError(getString(R.string.member_error_password_confirm));
            return;
        }
        setLoading(true);
        api.signUp(new MemberApi.Credentials(loginId, password)).enqueue(new ApiCallback<SuccessResponse>(this) {
            @Override
            public void onSuccess(SuccessResponse body) {
                toast(R.string.member_sign_up_done);
                setSignUpMode(false);
                editLoginId.setText(loginId);
                editPassword.setText("");
            }

            @Override
            public void onComplete() {
                setLoading(false);
            }
        });
    }

    /** 탈퇴 선택 — 비밀번호 확인창 */
    private void selectWithdrawal() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint(R.string.member_hint_password);
        FrameLayout box = new FrameLayout(this);
        int side = getResources().getDimensionPixelSize(R.dimen.space_xl);
        box.setPadding(side, getResources().getDimensionPixelSize(R.dimen.space_s), side, 0);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle(R.string.member_withdraw_title)
                .setMessage(R.string.member_withdraw_message)
                .setView(box)
                .setPositiveButton(R.string.member_withdraw_confirm, (d, w) -> confirmWithdrawal(input.getText().toString()))
                .setNegativeButton(R.string.action_cancel, (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .show();
    }

    /** 탈퇴 확정. 비밀번호가 틀리면 서버가 401 을 주므로 공통 ApiCallback(401 → 로그아웃) 대신 직접 처리한다. */
    private void confirmWithdrawal(String password) {
        if (password.isEmpty()) {
            toast(R.string.member_error_empty);
            selectWithdrawal();
            return;
        }
        api.withdraw(new MemberApi.WithdrawRequest(password)).enqueue(new Callback<SuccessResponse>() {
            @Override
            public void onResponse(Call<SuccessResponse> call, Response<SuccessResponse> response) {
                if (isFinishing()) {
                    return;
                }
                if (response.isSuccessful()) {
                    TokenStore.clear();
                    toast(R.string.member_withdraw_done);
                    Intent intent = new Intent(MemberView.this, MemberView.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                } else {
                    Toast.makeText(MemberView.this, ApiErrorParser.parse(response).message, Toast.LENGTH_SHORT).show();
                    selectWithdrawal();
                }
            }

            @Override
            public void onFailure(Call<SuccessResponse> call, Throwable t) {
                if (!isFinishing()) {
                    toast(R.string.error_network);
                    finish();
                }
            }
        });
    }

    // ---- 화면 도우미 ----
    private void setSignUpMode(boolean signUp) {
        signUpMode = signUp;
        textTitle.setText(signUp ? R.string.member_title_sign_up : R.string.member_title_login);
        textSubtitle.setText(signUp ? R.string.member_subtitle_sign_up : R.string.member_subtitle_login);
        layoutPasswordConfirm.setVisibility(signUp ? View.VISIBLE : View.GONE);
        btnSubmit.setText(signUp ? R.string.member_action_sign_up : R.string.member_action_login);
        btnToggleMode.setText(signUp ? R.string.member_toggle_to_login : R.string.member_toggle_to_sign_up);
        clearErrors();
        editPasswordConfirm.setText("");
    }

    private void clearErrors() {
        layoutLoginId.setError(null);
        layoutPassword.setError(null);
        layoutPasswordConfirm.setError(null);
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSubmit.setEnabled(!loading);
        btnToggleMode.setEnabled(!loading);
    }

    private void openMenu() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void toast(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show();
    }
}
