// 담당: 고영창 ② | 증상 문장 다듬기·검사 (서버 SymptomInputController 와 같은 규칙, 공통 계약 9장 ②)
// 화면(Activity)과 떼어 두어 JUnit 으로 바로 시험할 수 있게 한다.
package com.mnu.hospital.ui.symptom;

/**
 * 증상 문장을 서버로 보내기 전에 다듬고 검사한다.
 *
 * <ul>
 *   <li>앞뒤 공백을 지우고, 연속된 공백·줄바꿈은 공백 하나로 줄인다</li>
 *   <li>공백을 뺀 글자가 2자 이상이어야 한다</li>
 *   <li>다듬은 문장이 500자 이하여야 한다</li>
 * </ul>
 */
public final class SymptomValidator {
    /** 공백을 뺀 최소 글자 수 */
    public static final int TEXT_MIN = 2;
    /** 최대 글자 수 (입력창 글자 수 표시와 같음) */
    public static final int TEXT_MAX = 500;

    /** 검사 결과 */
    public enum Result {
        /** 통과 */
        OK,
        /** 너무 짧음 (공백 제외 2자 미만) */
        TOO_SHORT,
        /** 너무 김 (500자 초과) */
        TOO_LONG
    }

    private SymptomValidator() {
    }

    /**
     * 문장을 다듬는다: 앞뒤 공백 제거, 연속 공백·줄바꿈 → 공백 하나.
     *
     * @param text 입력창 문장 (null 이면 빈 문자열)
     * @return 다듬은 문장
     */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.trim().replaceAll("\\s+", " ");
    }

    /**
     * 다듬은 문장을 검사한다.
     *
     * @param normalized {@link #normalize(String)} 결과
     * @return 검사 결과
     */
    public static Result validate(String normalized) {
        if (normalized == null || normalized.replace(" ", "").length() < TEXT_MIN) {
            return Result.TOO_SHORT;
        }
        if (normalized.length() > TEXT_MAX) {
            return Result.TOO_LONG;
        }
        return Result.OK;
    }

    /**
     * 음성 인식 결과를 지금 입력된 문장 뒤에 붙인다. 500자를 넘으면 뒤를 자른다.
     *
     * @param current 입력창에 이미 있는 문장
     * @param spoken  음성 인식으로 받은 문장
     * @return 입력창에 넣을 문장
     */
    public static String appendSpoken(String current, String spoken) {
        String head = current == null ? "" : current.trim();
        String tail = spoken == null ? "" : spoken.trim();
        String merged;
        if (head.isEmpty()) {
            merged = tail;
        } else if (tail.isEmpty()) {
            merged = head;
        } else {
            merged = head + " " + tail;
        }
        return merged.length() > TEXT_MAX ? merged.substring(0, TEXT_MAX) : merged;
    }

    /**
     * 자주 쓰는 증상 칩을 눌렀을 때 입력칸 끝에 "쉼표 + 증상"으로 붙인다.
     * 이미 들어 있는 증상이면 그대로 두고, 500자를 넘으면 붙이지 않는다.
     *
     * @param current 지금 입력칸 글
     * @param keyword 누른 칩의 증상 (예: "두통")
     * @return 붙인 뒤의 글
     */
    public static String appendKeyword(String current, String keyword) {
        String head = current == null ? "" : current.trim();
        String word = keyword == null ? "" : keyword.trim();
        if (word.isEmpty() || head.contains(word)) {
            return head;
        }
        String merged = head.isEmpty() ? word : head + ", " + word;
        return merged.length() > TEXT_MAX ? head : merged;
    }
}
