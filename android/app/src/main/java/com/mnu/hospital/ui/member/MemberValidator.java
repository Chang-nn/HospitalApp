// 담당: 고영창 ① | 회원 입력 검사 (서버 MemberController 와 같은 규칙, 공통 계약 9장 ①)
// 화면(Activity)과 떼어 두어 JUnit 으로 바로 시험할 수 있게 한다.
package com.mnu.hospital.ui.member;

import java.util.regex.Pattern;

/**
 * 가입·로그인 입력값이 규칙에 맞는지 검사한다.
 *
 * <ul>
 *   <li>아이디: 영문·숫자·밑줄(_) 4~20자</li>
 *   <li>비밀번호: 8~64자</li>
 *   <li>가입할 때는 비밀번호 확인이 비밀번호와 같아야 한다</li>
 * </ul>
 *
 * <p>서버도 같은 규칙으로 다시 검사하므로, 이 클래스는 요청을 보내기 전에 화면에서
 * 바로 오류를 보여 주기 위한 것이다.</p>
 */
public final class MemberValidator {
    /** 아이디 최소 길이 */
    public static final int LOGIN_ID_MIN = 4;
    /** 아이디 최대 길이 */
    public static final int LOGIN_ID_MAX = 20;
    /** 비밀번호 최소 길이 */
    public static final int PASSWORD_MIN = 8;
    /** 비밀번호 최대 길이 */
    public static final int PASSWORD_MAX = 64;

    private static final Pattern LOGIN_ID =
            Pattern.compile("[A-Za-z0-9_]{" + LOGIN_ID_MIN + "," + LOGIN_ID_MAX + "}");

    /** 가입 입력 검사 결과. 여러 문제가 있으면 화면 위쪽 칸의 문제를 먼저 알린다. */
    public enum SignUpResult {
        /** 모두 통과 */
        OK,
        /** 아이디 형식이 틀림 */
        INVALID_LOGIN_ID,
        /** 비밀번호 길이가 틀림 */
        INVALID_PASSWORD,
        /** 비밀번호 확인이 다름 */
        PASSWORD_MISMATCH
    }

    private MemberValidator() {
    }

    /**
     * 아이디 형식을 검사한다.
     *
     * @param loginId 앞뒤 공백을 뺀 아이디 (null 이면 false)
     * @return 영문·숫자·_ 4~20자이면 true
     */
    public static boolean isValidLoginId(String loginId) {
        return loginId != null && LOGIN_ID.matcher(loginId).matches();
    }

    /**
     * 비밀번호 길이를 검사한다. 공백도 한 글자로 센다 (서버와 같음).
     *
     * @param password 비밀번호 (null 이면 false)
     * @return 8~64자이면 true
     */
    public static boolean isValidPassword(String password) {
        return password != null
                && password.length() >= PASSWORD_MIN
                && password.length() <= PASSWORD_MAX;
    }

    /**
     * 로그인 입력이 비어 있지 않은지 검사한다. 로그인은 형식을 따지지 않고
     * 서버가 아이디·비밀번호를 함께 확인한다 (아이디 존재 여부를 드러내지 않기 위해).
     *
     * @param loginId  앞뒤 공백을 뺀 아이디
     * @param password 비밀번호
     * @return 둘 다 한 글자 이상이면 true
     */
    public static boolean isLoginFilled(String loginId, String password) {
        return loginId != null && !loginId.isEmpty() && password != null && !password.isEmpty();
    }

    /**
     * 가입 입력 전체를 검사한다.
     *
     * @param loginId  앞뒤 공백을 뺀 아이디
     * @param password 비밀번호
     * @param confirm  비밀번호 확인
     * @return 첫 번째로 발견한 문제, 없으면 {@link SignUpResult#OK}
     */
    public static SignUpResult validateSignUp(String loginId, String password, String confirm) {
        if (!isValidLoginId(loginId)) {
            return SignUpResult.INVALID_LOGIN_ID;
        }
        if (!isValidPassword(password)) {
            return SignUpResult.INVALID_PASSWORD;
        }
        if (!password.equals(confirm)) {
            return SignUpResult.PASSWORD_MISMATCH;
        }
        return SignUpResult.OK;
    }
}
