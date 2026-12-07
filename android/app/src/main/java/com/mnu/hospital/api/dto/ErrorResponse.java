// 담당: 고영창 (공통) | 오류 응답 {"error": {"code", "message"}} (공통 계약 10장)
package com.mnu.hospital.api.dto;

public class ErrorResponse {
    public Error error;

    public static class Error {
        public String code;
        public String message;
    }
}
