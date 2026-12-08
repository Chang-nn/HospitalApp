// 담당: 고영창 ① | 회원 화면 — 로그인·가입·탈퇴 (클래스 다이어그램 MemberView)
// - 시작 화면(StartView)의 [로그인]/[회원가입] 으로 들어온다 (EXTRA_SIGN_UP)
// - 로그인 성공: TokenStore.save() → MainActivity
// - 가입 성공: 같은 아이디·비밀번호로 바로 로그인해 메뉴로 간다
// - 키보드의 완료 키를 누르면 로그인(가입) 버튼을 누른 것과 같다
// - 탈퇴: 메뉴에서 EXTRA_WITHDRAW 로 들어오면 비밀번호 확인 시트 → 탈퇴 → 시작 화면
package com.mnu.hospital.ui.member;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.android.material.textfield.TextInputLayout;

import com.mnu.hospital.R;
import com.mnu.hospital.api.ApiCallback;
import com.mnu.hospital.api.ApiClient;
import com.mnu.hospital.api.ApiErrorParser;
import com.mnu.hospital.api.MemberApi;
import com.mnu.hospital.api.TokenStore;
import com.mnu.hospital.api.dto.LoginResultDto;
import com.mnu.hospital.api.dto.SuccessResponse;
import com.mnu.hospital.ui.common.ConfirmSheet;
import com.mnu.hospital.ui.common.HospitalActivity;
import com.mnu.hospital.ui.common.Notice;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MemberView extends HospitalActivity {
    /** 메뉴(MainActivity)에서 탈퇴를 고르면 true 로 넘긴다. */
    public static final String EXTRA_WITHDRAW = "withdraw";
    /** 시작 화면에서 [회원가입] 을 고르면 true 로 넘긴다. */
    public static final String EXTRA_SIGN_UP = "signUp";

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

    /**
     * 시작 화면에서 로그인·가입 화면을 연다.
     *
     * @param context 지금 화면
     * @param signUp  true 면 가입 모드로 연다
     * @return MemberView Intent
     */
    public static Intent loginIntent(Context context, boolean signUp) {
        return new Intent(context, MemberView.class).putExtra(EXTRA_SIGN_UP, signUp);
    }

    /**
     * 메뉴에서 탈퇴 확인 시트를 연다.
     *
     * @param context 지금 화면
     * @return 탈퇴 모드 Intent
     */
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
        if (withdraw) {
            // 탈퇴는 로그인 입력칸 없이 빈 바탕 위에 확인 시트만 띄운다
            View blank = new View(this);
            blank.setBackgroundResource(R.color.background);
            setContentView(blank);
            setTitle(R.string.member_withdraw_title);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(false);
            }
            selectWithdrawal();
            return;
        }
        setContentView(R.layout.activity_member);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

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
        // 마지막 입력칸에서 키보드 완료 키 → 제출
        TextView.OnEditorActionListener submitOnDone = (view, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE && btnSubmit.isEnabled()) {
                btnSubmit.performClick();
                return true;
            }
            return false;
        };
        editPassword.setOnEditorActionListener(submitOnDone);
        editPasswordConfirm.setOnEditorActionListener(submitOnDone);
        setSignUpMode(getIntent().getBooleanExtra(EXTRA_SIGN_UP, false));
    }

    /** 로그인 요청 */
    private void requestLogin() {
        String loginId = editLoginId.getText().toString().trim();
        String password = editPassword.getText().toString();
        if (!MemberValidator.isLoginFilled(loginId, password)) {
            toast(R.string.member_error_empty);
            return;
        }
        login(loginId, password);
    }

    /** 서버에 로그인한다. 성공하면 메뉴로 (가입 직후 자동 로그인에도 쓴다). */
    private void login(String loginId, String password) {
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

    /** 가입 요청 (서버와 같은 규칙으로 먼저 확인한다: {@link MemberValidator}) */
    private void requestSignUp() {
        String loginId = editLoginId.getText().toString().trim();
        String password = editPassword.getText().toString();
        String confirm = editPasswordConfirm.getText().toString();
        clearErrors();
        switch (MemberValidator.validateSignUp(loginId, password, confirm)) {
            case INVALID_LOGIN_ID:
                layoutLoginId.setError(getString(R.string.member_error_login_id));
                return;
            case INVALID_PASSWORD:
                layoutPassword.setError(getString(R.string.member_error_password));
                return;
            case PASSWORD_MISMATCH:
                layoutPasswordConfirm.setError(getString(R.string.member_error_password_confirm));
                return;
            default:
                break;
        }
        setLoading(true);
        api.signUp(new MemberApi.Credentials(loginId, password)).enqueue(new ApiCallback<SuccessResponse>(this) {
            @Override
            public void onSuccess(SuccessResponse body) {
                // 가입 직후 같은 아이디·비밀번호로 바로 로그인한다
                Notice.carry(getText(R.string.member_sign_up_done));
                login(loginId, password);
            }

            @Override
            public void onComplete() {
                setLoading(false);
            }
        });
    }

    /** 탈퇴 선택 — 비밀번호 확인 시트 (빈칸이면 시트가 닫히지 않는다). 취소하면 메뉴로 돌아간다. */
    private void selectWithdrawal() {
        new ConfirmSheet(this)
                .title(R.string.member_withdraw_title)
                .message(R.string.member_withdraw_message)
                .password(R.string.member_hint_password, R.string.member_error_password_empty)
                .confirm(R.string.member_withdraw_confirm, true)
                .onConfirm(this::confirmWithdrawal)
                .onCancel(this::finish)
                .show();
    }

    /** 탈퇴 확정. 비밀번호가 틀리면 서버가 401 을 주므로 공통 ApiCallback(401 → 로그아웃) 대신 직접 처리한다. */
    private void confirmWithdrawal(String password) {
        api.withdraw(new MemberApi.WithdrawRequest(password)).enqueue(new Callback<SuccessResponse>() {
            @Override
            public void onResponse(Call<SuccessResponse> call, Response<SuccessResponse> response) {
                if (isFinishing()) {
                    return;
                }
                if (response.isSuccessful()) {
                    TokenStore.clear();
                    Notice.carry(getText(R.string.member_withdraw_done));
                    startActivity(StartView.restartIntent(MemberView.this));
                } else {
                    Notice.show(MemberView.this, ApiErrorParser.parse(response).message);
                    selectWithdrawal();
                }
            }

            @Override
            public void onFailure(Call<SuccessResponse> call, Throwable t) {
                if (!isFinishing()) {
                    Notice.show(MemberView.this, R.string.error_network);
                    finish();
                }
            }
        });
    }

    // ---- 화면 도우미 ----
    private void setSignUpMode(boolean signUp) {
        signUpMode = signUp;
        setTitle(signUp ? R.string.member_title_sign_up : R.string.member_title_login);
        textTitle.setText(signUp ? R.string.member_title_sign_up : R.string.member_title_login);
        textSubtitle.setText(signUp ? R.string.member_subtitle_sign_up : R.string.member_subtitle_login);
        layoutPasswordConfirm.setVisibility(signUp ? View.VISIBLE : View.GONE);
        // 가입 모드에서는 비밀번호 다음 칸(비밀번호 확인)으로, 로그인 모드에서는 바로 제출
        editPassword.setImeOptions(signUp ? EditorInfo.IME_ACTION_NEXT : EditorInfo.IME_ACTION_DONE);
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

    /** 시작·로그인 화면을 모두 닫고 메뉴를 연다 (뒤로 가기로 로그인 화면에 돌아오지 않게). */
    private void openMenu() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void toast(int resId) {
        Notice.show(this, resId);
    }
}
