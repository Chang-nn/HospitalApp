// 담당: 고영창 ① | 회원 API (공통 계약 9장 ①)
package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.LoginResultDto;
import com.mnu.hospital.api.dto.SuccessResponse;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

/** 회원 가입·로그인·탈퇴 API (공통 계약 9장 ①). */
public interface MemberApi {
    /** 회원 가입. 아이디가 이미 있으면 409 DUPLICATE_LOGIN_ID. */
    @POST("members")
    Call<SuccessResponse> signUp(@Body Credentials body);

    /** 로그인. 성공하면 토큰과 역할을 받는다. 틀리면 401, 탈퇴 계정이면 409. */
    @POST("auth/login")
    Call<LoginResultDto> login(@Body Credentials body);

    /** 회원 탈퇴. 비밀번호를 다시 확인하고, 확정된 예약도 함께 취소된다. */
    @POST("members/me/withdraw")
    Call<SuccessResponse> withdraw(@Body WithdrawRequest body);

    /** {"loginId", "password"} — 가입·로그인 요청 */
    class Credentials {
        public final String loginId;
        public final String password;

        public Credentials(String loginId, String password) {
            this.loginId = loginId;
            this.password = password;
        }
    }

    /** {"confirmPassword"} — 탈퇴 요청 */
    class WithdrawRequest {
        public final String confirmPassword;

        public WithdrawRequest(String confirmPassword) {
            this.confirmPassword = confirmPassword;
        }
    }
}
