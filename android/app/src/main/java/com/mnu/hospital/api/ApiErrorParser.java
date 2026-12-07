// 담당: 고영창 (공통) | 서버 오류 응답 {"error":{"code","message"}} 읽기
package com.mnu.hospital.api;

import com.google.gson.Gson;
import com.mnu.hospital.api.dto.ErrorResponse;

import retrofit2.Response;

public final class ApiErrorParser {
    private static final Gson GSON = new Gson();

    private ApiErrorParser() {
    }

    /** 오류 응답을 읽는다. 읽을 수 없으면 code=SERVER_ERROR 와 기본 문구. */
    public static ErrorResponse.Error parse(Response<?> response) {
        try {
            if (response.errorBody() != null) {
                ErrorResponse body = GSON.fromJson(response.errorBody().charStream(), ErrorResponse.class);
                if (body != null && body.error != null && body.error.message != null) {
                    return body.error;
                }
            }
        } catch (RuntimeException ignored) {
            // 형식이 다르면 아래 기본값
        }
        ErrorResponse.Error fallback = new ErrorResponse.Error();
        fallback.code = "SERVER_ERROR";
        fallback.message = "요청을 처리하지 못했습니다. (" + response.code() + ")";
        return fallback;
    }
}
