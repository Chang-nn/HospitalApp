// 담당: 고영창 (공통) | ApiErrorParser 단위 테스트 (JUnit 4)
package com.mnu.hospital.api;

import static org.junit.Assert.assertEquals;

import com.mnu.hospital.api.dto.ErrorResponse;

import org.junit.Test;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import retrofit2.Response;

/** 서버 오류 응답 {"error":{"code","message"}} 읽기 테스트 (공통 계약 10장). */
public class ApiErrorParserTest {
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private static Response<Object> errorResponse(int status, String body) {
        return Response.error(status, ResponseBody.create(body, JSON));
    }

    @Test
    public void 계약형식이면_code와_message를_그대로_읽는다() {
        ErrorResponse.Error error = ApiErrorParser.parse(errorResponse(409,
                "{\"error\":{\"code\":\"SLOT_UNAVAILABLE\",\"message\":\"이미 예약된 시간입니다.\"}}"));
        assertEquals("SLOT_UNAVAILABLE", error.code);
        assertEquals("이미 예약된 시간입니다.", error.message);
    }

    @Test
    public void JSON이_아니면_SERVER_ERROR와_상태코드() {
        ErrorResponse.Error error = ApiErrorParser.parse(errorResponse(502, "<html>Bad Gateway</html>"));
        assertEquals("SERVER_ERROR", error.code);
        assertEquals("요청을 처리하지 못했습니다. (502)", error.message);
    }

    @Test
    public void error_항목이_없으면_기본값() {
        ErrorResponse.Error error = ApiErrorParser.parse(errorResponse(500, "{\"message\":\"oops\"}"));
        assertEquals("SERVER_ERROR", error.code);
        assertEquals("요청을 처리하지 못했습니다. (500)", error.message);
    }

    @Test
    public void message가_없으면_기본값() {
        ErrorResponse.Error error = ApiErrorParser.parse(errorResponse(400,
                "{\"error\":{\"code\":\"VALIDATION_ERROR\"}}"));
        assertEquals("SERVER_ERROR", error.code);
    }

    @Test
    public void 본문이_비어도_기본값() {
        ErrorResponse.Error error = ApiErrorParser.parse(errorResponse(500, ""));
        assertEquals("SERVER_ERROR", error.code);
        assertEquals("요청을 처리하지 못했습니다. (500)", error.message);
    }
}
