// 담당: 고영창 ① | 회원 API (공통 계약 9장 ①)
package com.mnu.hospital.api;

import com.mnu.hospital.api.dto.LoginResultDto;
import com.mnu.hospital.api.dto.SuccessResponse;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface MemberApi {
    @POST("members")
    Call<SuccessResponse> signUp(@Body Credentials body);

    @POST("auth/login")
    Call<LoginResultDto> login(@Body Credentials body);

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
