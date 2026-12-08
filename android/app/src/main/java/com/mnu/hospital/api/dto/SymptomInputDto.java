// 담당: 고영창 ② | SymptomInputDto (공통 계약 8장)
package com.mnu.hospital.api.dto;

/** 증상 분석 요청 본문 */
public class SymptomInputDto {
    /** 입력 방식 */
    public InputType inputType;
    /** 다듬은 증상 문장 (공백 제외 2자 이상, 500자 이하) */
    public String text;

    /**
     * 분석 요청 본문을 만든다.
     *
     * @param inputType 입력 방식
     * @param text      다듬은 증상 문장
     */
    public SymptomInputDto(InputType inputType, String text) {
        this.inputType = inputType;
        this.text = text;
    }
}
