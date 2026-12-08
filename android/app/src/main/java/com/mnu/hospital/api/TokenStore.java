// 담당: 고영창 (공통) | 로그인 결과(memberId, role, doctorId, token) 저장
package com.mnu.hospital.api;

import android.content.Context;
import android.content.SharedPreferences;

import com.mnu.hospital.api.dto.LoginResultDto;
import com.mnu.hospital.api.dto.MemberRole;

/**
 * 로그인 결과(토큰, 회원 번호, 역할, 의료진 번호)를 기기에 저장하고 읽는다.
 * {@link com.mnu.hospital.HospitalApp} 이 시작할 때 {@link #init(Context)} 를 부른다.
 */
public final class TokenStore {
    private static final String PREFS = "auth";
    private static final String KEY_TOKEN = "token";
    private static final String KEY_MEMBER_ID = "memberId";
    private static final String KEY_ROLE = "role";
    private static final String KEY_DOCTOR_ID = "doctorId";

    private static SharedPreferences prefs;

    private TokenStore() {
    }

    /**
     * 저장소를 준비한다. 앱 시작 때 한 번 부른다.
     *
     * @param context 아무 Context (Application Context 로 바꿔 쓴다)
     */
    public static void init(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * 로그인 결과를 저장한다. 의료진이 아니면 doctorId 는 지운다.
     *
     * @param result 서버의 로그인 응답
     */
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

    /** @return 저장된 토큰이 있으면 true */
    public static boolean isLoggedIn() {
        return getToken() != null;
    }

    /** @return 저장된 JWT, 없으면 null */
    public static String getToken() {
        return prefs == null ? null : prefs.getString(KEY_TOKEN, null);
    }

    /** @return 로그인한 회원 번호, 없으면 -1 */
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

    /** 로그아웃·탈퇴·401 때 저장된 로그인 정보를 모두 지운다. */
    public static void clear() {
        prefs.edit().clear().apply();
    }
}
