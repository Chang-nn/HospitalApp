// 담당: 고영창 ② | SymptomInputDto (공통 계약 8장)
package com.mnu.hospital.api.dto;

public class SymptomInputDto {
    public InputType inputType;
    public String text;

    public SymptomInputDto(InputType inputType, String text) {
        this.inputType = inputType;
        this.text = text;
    }
}
