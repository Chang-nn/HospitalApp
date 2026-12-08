// 담당: 고영창 (공통) | 앱 알림 — 안드로이드 기본 Toast 대신 화면 아래에 앱 색으로 잠깐 보이는 알림 막대
// - Notice.show(activity, "저장했습니다.")
// - 알림을 띄운 화면이 곧 닫히면(finish) 다음에 보이는 화면에서 이어서 보여 준다
// - 화면을 바꾸면서 남길 때는 Notice.carry("...") 후 startActivity
package com.mnu.hospital.ui.common;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.snackbar.Snackbar;
import com.mnu.hospital.R;

import java.lang.ref.WeakReference;

/**
 * 앱 스타일 알림 막대. 짧은 안내 문구를 화면 아래에 2~3초 보여 준다.
 */
public final class Notice {
    /** 다음 화면에 넘길 알림 (없으면 null) */
    private static CharSequence pendingText;
    /** pendingText 를 이미 보여 준 화면 (그 화면에서는 다시 보이지 않는다) */
    private static WeakReference<Activity> pendingOwner = new WeakReference<>(null);

    private Notice() {
    }

    /**
     * 알림을 보여 준다. 화면이 닫히는 중이면 다음 화면에서 보여 준다.
     *
     * @param activity 알림을 띄울 화면
     * @param text     보여 줄 문구
     */
    public static void show(Activity activity, CharSequence text) {
        pendingText = text;
        pendingOwner = new WeakReference<>(activity);
        if (!activity.isFinishing()) {
            display(activity, text);
        }
    }

    /**
     * 문자열 리소스로 알림을 보여 준다.
     *
     * @param activity 알림을 띄울 화면
     * @param resId    문자열 리소스 id
     */
    public static void show(Activity activity, int resId) {
        show(activity, activity.getText(resId));
    }

    /**
     * 지금 화면에는 띄우지 않고 다음에 보이는 화면에서 보여 준다. 화면을 바꾸기 직전에 부른다.
     *
     * @param text 보여 줄 문구
     */
    public static void carry(CharSequence text) {
        pendingText = text;
        pendingOwner = new WeakReference<>(null);
    }

    /** 넘겨받은 알림이 있으면 이 화면에서 보여 준다 ({@link HospitalActivity#onResume()}). */
    static void showPending(Activity activity) {
        if (pendingText == null || pendingOwner.get() == activity) {
            return;
        }
        CharSequence text = pendingText;
        pendingText = null;
        display(activity, text);
    }

    /** 알림을 띄운 화면이 닫히지 않고 가려지기만 하면 넘길 알림을 지운다. */
    static void onPause(Activity activity) {
        if (pendingOwner.get() == activity && !activity.isFinishing()) {
            pendingText = null;
        }
    }

    /** 알림 막대를 그린다: 진한 회색 바탕, 흰 글자, 최대 3줄. */
    private static void display(Activity activity, CharSequence text) {
        View root = activity.findViewById(android.R.id.content);
        if (root == null) {
            return;
        }
        Snackbar bar = Snackbar.make(root, text, Snackbar.LENGTH_LONG);
        bar.setBackgroundTint(ContextCompat.getColor(activity, R.color.text_primary));
        bar.setTextColor(ContextCompat.getColor(activity, R.color.on_primary));
        TextView label = bar.getView().findViewById(com.google.android.material.R.id.snackbar_text);
        if (label != null) {
            label.setMaxLines(3);
            label.setTextSize(15);
        }
        bar.show();
    }
}
