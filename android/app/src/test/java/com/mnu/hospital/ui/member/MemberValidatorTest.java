// 담당: 고영창 ① | MemberValidator 단위 테스트 (JUnit 4)
// 서버 tests/test_member.py 의 가입 규칙과 같은 경계값을 시험한다.
package com.mnu.hospital.ui.member;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.mnu.hospital.ui.member.MemberValidator.SignUpResult;

import org.junit.Test;

/** 회원 입력 검사 규칙 테스트: 아이디 형식, 비밀번호 길이, 비밀번호 확인. */
public class MemberValidatorTest {

    private static String repeat(char c, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    // ---- 아이디 ----

    @Test
    public void loginId_영문숫자밑줄_허용() {
        assertTrue(MemberValidator.isValidLoginId("user_01"));
        assertTrue(MemberValidator.isValidLoginId("ABCD"));
    }

    @Test
    public void loginId_길이경계_4자와20자는_허용() {
        assertTrue(MemberValidator.isValidLoginId(repeat('a', 4)));
        assertTrue(MemberValidator.isValidLoginId(repeat('a', 20)));
    }

    @Test
    public void loginId_길이경계_3자와21자는_거부() {
        assertFalse(MemberValidator.isValidLoginId(repeat('a', 3)));
        assertFalse(MemberValidator.isValidLoginId(repeat('a', 21)));
    }

    @Test
    public void loginId_허용하지않는_문자는_거부() {
        assertFalse(MemberValidator.isValidLoginId("한글아이디"));
        assertFalse(MemberValidator.isValidLoginId("user-01"));
        assertFalse(MemberValidator.isValidLoginId("user 01"));
        assertFalse(MemberValidator.isValidLoginId("user@mail"));
    }

    @Test
    public void loginId_null과_빈값은_거부() {
        assertFalse(MemberValidator.isValidLoginId(null));
        assertFalse(MemberValidator.isValidLoginId(""));
    }

    // ---- 비밀번호 ----

    @Test
    public void password_길이경계_8자와64자는_허용() {
        assertTrue(MemberValidator.isValidPassword(repeat('p', 8)));
        assertTrue(MemberValidator.isValidPassword(repeat('p', 64)));
    }

    @Test
    public void password_길이경계_7자와65자는_거부() {
        assertFalse(MemberValidator.isValidPassword(repeat('p', 7)));
        assertFalse(MemberValidator.isValidPassword(repeat('p', 65)));
    }

    @Test
    public void password_공백도_한글자로_센다() {
        assertTrue(MemberValidator.isValidPassword("pass word"));
        assertFalse(MemberValidator.isValidPassword(null));
    }

    // ---- 로그인 빈칸 ----

    @Test
    public void login_둘다_입력해야_요청한다() {
        assertTrue(MemberValidator.isLoginFilled("user01", "x"));
        assertFalse(MemberValidator.isLoginFilled("", "password1"));
        assertFalse(MemberValidator.isLoginFilled("user01", ""));
        assertFalse(MemberValidator.isLoginFilled(null, null));
    }

    // ---- 가입 전체 ----

    @Test
    public void signUp_모두맞으면_OK() {
        assertEquals(SignUpResult.OK,
                MemberValidator.validateSignUp("user_01", "password1", "password1"));
    }

    @Test
    public void signUp_비밀번호확인이_다르면_PASSWORD_MISMATCH() {
        assertEquals(SignUpResult.PASSWORD_MISMATCH,
                MemberValidator.validateSignUp("user_01", "password1", "password2"));
        assertEquals(SignUpResult.PASSWORD_MISMATCH,
                MemberValidator.validateSignUp("user_01", "password1", null));
    }

    @Test
    public void signUp_여러문제가_있으면_위쪽칸부터_알린다() {
        // 아이디·비밀번호·확인이 모두 틀려도 아이디 오류가 먼저
        assertEquals(SignUpResult.INVALID_LOGIN_ID,
                MemberValidator.validateSignUp("ab", "short", "other"));
        // 아이디가 맞으면 다음은 비밀번호 길이
        assertEquals(SignUpResult.INVALID_PASSWORD,
                MemberValidator.validateSignUp("user_01", "short", "other"));
    }
}
