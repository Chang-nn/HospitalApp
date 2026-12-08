// 담당: 고영창 (공통) | 오류 응답 {"error": {"code", "message"}} (공통 계약 10장)
package com.mnu.hospital.api.dto;

/** 오류 응답 본문 */
public class ErrorResponse {
    /** 오류 내용 */
    public Error error;

    /** 오류 코드와 사용자에게 보여 줄 문구 */
    public static class Error {
        /** 오류 코드 (예: VALIDATION_ERROR, SLOT_UNAVAILABLE) */
        public String code;
        /** 화면에 그대로 보여 줄 한글 문구 */
        public String message;
    }
}
