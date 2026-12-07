// 담당: 고영창 (공통) | 로그인 결과(memberId, role, doctorId, token) 저장
package com.mnu.hospital.api;

import android.content.Context;
import android.content.SharedPreferences;

import com.mnu.hospital.api.dto.LoginResultDto;
import com.mnu.hospital.api.dto.MemberRole;

public final class TokenStore {
    private static final String PREFS = "auth";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_MEMBER_ID = "memberId";
    private static final String KEY_ROLE = "role";
    private static final String KEY_DOCTOR_ID = "doctorId";

    private static SharedPreferences prefs;

    private TokenStore() {
    }

    public static void init(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void save(LoginResultDto result) {
        SharedPreferences.Editor e = prefs.edit()
                .putString(KEY_TOKEN, result.token)
                .putLong(KEY_MEMBER_ID, result.memberId == null ? -1L : result.memberId)
                .putString(KEY_ROLE, result.role == null ? null : result.role.name());
        if (result.doctorId != null) {
            e.putLong(KEY_DOCTOR_ID, result.doctorId);
        } else {
            e.remove(KEY_DOCTOR_ID);
        }
        e.apply();
    }

    public static boolean isLoggedIn() {
        return getToken() != null;
    }

    public static String getToken() {
        return prefs == null ? null : prefs.getString(KEY_TOKEN, null);
    }

    public static long getMemberId() {
        return prefs.getLong(KEY_MEMBER_ID, -1L);
    }

    /** 로그인하지 않았으면 null. */
    public static MemberRole getRole() {
        String role = prefs.getString(KEY_ROLE, null);
        return role == null ? null : MemberRole.valueOf(role);
    }

    /** 의료진 계정만 값이 있고, 그 밖에는 null. */
    public static Long getDoctorId() {
        return prefs.contains(KEY_DOCTOR_ID) ? prefs.getLong(KEY_DOCTOR_ID, -1L) : null;
    }

    public static void clear() {
        prefs.edit().clear().apply();
    }
}
