// 담당: 고영창 ② | SymptomValidator 단위 테스트 (JUnit 4)
// 서버 tests/test_symptom.py 의 입력 검사(공백 제외 2자 이상, 500자 이하)와 같은 경계값을 시험한다.
package com.mnu.hospital.ui.symptom;

import static org.junit.Assert.assertEquals;

import com.mnu.hospital.ui.symptom.SymptomValidator.Result;

import org.junit.Test;

/** 증상 문장 다듬기·검사·음성 결과 붙이기 테스트. */
public class SymptomValidatorTest {

    private static String repeat(char c, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }

    // ---- normalize ----

    @Test
    public void normalize_앞뒤공백과_연속공백_줄바꿈을_정리한다() {
        assertEquals("머리가 아프고 열이 나요",
                SymptomValidator.normalize("  머리가   아프고\n\n열이\t나요  "));
    }

    @Test
    public void normalize_null은_빈문자열() {
        assertEquals("", SymptomValidator.normalize(null));
    }

    // ---- validate ----

    @Test
    public void validate_공백제외_2자는_통과() {
        assertEquals(Result.OK, SymptomValidator.validate("두통"));
        assertEquals(Result.OK, SymptomValidator.validate("배 아파"));
    }

    @Test
    public void validate_공백제외_1자는_짧다() {
        assertEquals(Result.TOO_SHORT, SymptomValidator.validate("열"));
        // 공백을 빼면 1자
        assertEquals(Result.TOO_SHORT, SymptomValidator.validate(SymptomValidator.normalize(" 열 ")));
    }

    @Test
    public void validate_빈값과_null은_짧다() {
        assertEquals(Result.TOO_SHORT, SymptomValidator.validate(""));
        assertEquals(Result.TOO_SHORT, SymptomValidator.validate(null));
    }

    @Test
    public void validate_500자는_통과_501자는_길다() {
        assertEquals(Result.OK, SymptomValidator.validate(repeat('가', 500)));
        assertEquals(Result.TOO_LONG, SymptomValidator.validate(repeat('가', 501)));
    }

    // ---- appendSpoken ----

    @Test
    public void appendSpoken_입력창이_비어있으면_음성문장만() {
        assertEquals("기침이 나요", SymptomValidator.appendSpoken("", "  기침이 나요 "));
        assertEquals("기침이 나요", SymptomValidator.appendSpoken(null, "기침이 나요"));
    }

    @Test
    public void appendSpoken_기존문장_뒤에_공백하나로_붙인다() {
        assertEquals("열이 나요 기침도 해요",
                SymptomValidator.appendSpoken("열이 나요 ", "기침도 해요"));
    }

    @Test
    public void appendSpoken_음성문장이_비면_기존문장_그대로() {
        assertEquals("열이 나요", SymptomValidator.appendSpoken("열이 나요", "  "));
    }

    @Test
    public void appendSpoken_500자를_넘으면_자른다() {
        String merged = SymptomValidator.appendSpoken(repeat('가', 495), "나나나나나나나나나나");
        assertEquals(SymptomValidator.TEXT_MAX, merged.length());
        assertEquals(Result.OK, SymptomValidator.validate(merged));
    }

    @Test
    public void appendKeyword_emptyInput_becomesKeyword() {
        assertEquals("두통", SymptomValidator.appendKeyword("", "두통"));
        assertEquals("두통", SymptomValidator.appendKeyword(null, " 두통 "));
    }

    @Test
    public void appendKeyword_existingText_addsWithComma() {
        assertEquals("어제부터 열이 나요, 기침", SymptomValidator.appendKeyword("어제부터 열이 나요 ", "기침"));
    }

    @Test
    public void appendKeyword_alreadyIncluded_unchanged() {
        assertEquals("두통, 기침", SymptomValidator.appendKeyword("두통, 기침", "기침"));
    }

    @Test
    public void appendKeyword_overMax_unchanged() {
        String full = "가".repeat(SymptomValidator.TEXT_MAX - 2);
        assertEquals(full, SymptomValidator.appendKeyword(full, "두통"));
    }
}
