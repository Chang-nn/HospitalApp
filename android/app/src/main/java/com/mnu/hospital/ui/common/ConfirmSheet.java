// 담당: 고영창 (공통) | 확인 시트 — 안드로이드 기본 확인 팝업 대신 화면 아래에서 올라오는 앱 스타일 창
// 사용법:
//   new ConfirmSheet(this)
//       .title(R.string.xxx_title).message(R.string.xxx_message)
//       .confirm(R.string.xxx_ok, true)          // true 면 빨간 버튼 (삭제·취소처럼 되돌릴 수 없는 일)
//       .onConfirm(input -> doSomething())
//       .show();
// 비밀번호를 받아야 하면 .password(R.string.hint) — onConfirm 에 입력값이 넘어온다 (빈칸이면 닫히지 않는다).
package com.mnu.hospital.ui.common;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.textfield.TextInputLayout;
import com.mnu.hospital.R;

/**
 * 제목·설명·[취소][확인] 버튼이 있는 아래쪽 확인 시트. 비밀번호 입력칸을 붙일 수 있다.
 */
public final class ConfirmSheet {
    /** 확인을 눌렀을 때 불린다. */
    public interface OnConfirm {
        /**
         * @param input 입력칸에 쓴 값 (입력칸이 없으면 빈 문자열)
         */
        void onConfirm(String input);
    }

    private final Activity activity;
    private CharSequence title;
    private CharSequence message;
    private CharSequence confirmText;
    private CharSequence cancelText;
    private boolean danger;
    private CharSequence inputHint;
    private CharSequence emptyError;
    private OnConfirm onConfirm;
    private Runnable onCancel;

    /**
     * @param activity 시트를 띄울 화면
     */
    public ConfirmSheet(Activity activity) {
        this.activity = activity;
        this.confirmText = activity.getText(R.string.action_ok);
    }

    /** @param resId 제목 문자열 @return this */
    public ConfirmSheet title(int resId) {
        this.title = activity.getText(resId);
        return this;
    }

    /** @param text 제목 @return this */
    public ConfirmSheet title(CharSequence text) {
        this.title = text;
        return this;
    }

    /** @param resId 설명 문자열 @return this */
    public ConfirmSheet message(int resId) {
        this.message = activity.getText(resId);
        return this;
    }

    /** @param text 설명 @return this */
    public ConfirmSheet message(CharSequence text) {
        this.message = text;
        return this;
    }

    /**
     * 확인 버튼 문구와 색.
     *
     * @param resId    버튼 문구
     * @param isDanger true 면 빨간 버튼
     * @return this
     */
    public ConfirmSheet confirm(int resId, boolean isDanger) {
        this.confirmText = activity.getText(resId);
        this.danger = isDanger;
        return this;
    }

    /**
     * 취소 버튼 문구 (기본 "취소"). 확인 버튼도 "취소"로 시작하면 헷갈리므로 "닫기" 등으로 바꾼다.
     *
     * @param resId 버튼 문구
     * @return this
     */
    public ConfirmSheet cancelText(int resId) {
        this.cancelText = activity.getText(resId);
        return this;
    }

    /**
     * 비밀번호 입력칸을 붙인다. 빈칸으로 확인을 누르면 입력칸 아래에 오류를 보이고 닫지 않는다.
     *
     * @param hintRes  입력칸 안내 문구
     * @param errorRes 빈칸일 때 보일 오류 문구
     * @return this
     */
    public ConfirmSheet password(int hintRes, int errorRes) {
        this.inputHint = activity.getText(hintRes);
        this.emptyError = activity.getText(errorRes);
        return this;
    }

    /** @param listener 확인을 누르면 할 일 @return this */
    public ConfirmSheet onConfirm(OnConfirm listener) {
        this.onConfirm = listener;
        return this;
    }

    /** @param listener 취소(버튼·뒤로 가기·바깥 누르기)하면 할 일 @return this */
    public ConfirmSheet onCancel(Runnable listener) {
        this.onCancel = listener;
        return this;
    }

    /**
     * 시트를 띄운다. 화면이 닫히는 중이면 띄우지 않는다.
     *
     * @return 띄운 시트 (띄우지 않았으면 null)
     */
    public BottomSheetDialog show() {
        if (activity.isFinishing()) {
            return null;
        }
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View view = LayoutInflater.from(dialog.getContext()).inflate(R.layout.sheet_confirm, null);
        dialog.setContentView(view);

        TextView titleView = view.findViewById(R.id.textSheetTitle);
        TextView messageView = view.findViewById(R.id.textSheetMessage);
        TextInputLayout inputLayout = view.findViewById(R.id.layoutSheetInput);
        EditText input = view.findViewById(R.id.editSheetInput);
        Button cancel = view.findViewById(R.id.btnSheetCancel);
        Button primary = view.findViewById(R.id.btnSheetConfirm);
        Button dangerButton = view.findViewById(R.id.btnSheetDanger);
        Button confirm = danger ? dangerButton : primary;
        primary.setVisibility(danger ? View.GONE : View.VISIBLE);
        dangerButton.setVisibility(danger ? View.VISIBLE : View.GONE);

        titleView.setText(title);
        titleView.setVisibility(title == null ? View.GONE : View.VISIBLE);
        messageView.setText(message);
        messageView.setVisibility(message == null ? View.GONE : View.VISIBLE);
        confirm.setText(confirmText);
        if (cancelText != null) {
            cancel.setText(cancelText);
        }
        if (inputHint != null) {
            inputLayout.setVisibility(View.VISIBLE);
            inputLayout.setHint(inputHint);
        }

        cancel.setOnClickListener(v -> dialog.cancel());
        dialog.setOnCancelListener(d -> {
            if (onCancel != null) {
                onCancel.run();
            }
        });
        confirm.setOnClickListener(v -> {
            String value = input.getText() == null ? "" : input.getText().toString();
            if (inputHint != null && value.isEmpty()) {
                inputLayout.setError(emptyError);
                return;
            }
            dialog.dismiss();
            if (onConfirm != null) {
                onConfirm.onConfirm(value);
            }
        });

        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.show();
        return dialog;
    }
}
