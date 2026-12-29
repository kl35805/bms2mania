package io.github.kl35805.bms2mania.bms;

import java.util.Objects;

/**
 * {@code #RANDOM} 또는 {@code #SETRANDOM}에서 실제로 쓴 값 하나.
 * <p>
 * 어떤 분기를 골랐는지에 따라 노트와 타이밍이 달라지므로, 변환 리포트에 그대로 보여 준다.
 *
 * @param lineNumber 제어문이 있는 줄 번호 (1부터)
 * @param line       원래 줄 내용 (예: {@code #RANDOM 6})
 * @param value      실제로 쓴 값 (1 이상)
 */
public record RandomSelection(int lineNumber, String line, int value) {

    public RandomSelection {
        if (lineNumber < 1) {
            throw new IllegalArgumentException("lineNumber must be positive: " + lineNumber);
        }
        Objects.requireNonNull(line, "line");
        if (value < 1) {
            throw new IllegalArgumentException("value must be positive: " + value);
        }
    }

    /** 보고서용 한 줄 요약. 예: {@code 1270행: #random 6 → 1} */
    public String message() {
        return lineNumber + "행: " + line + " → " + value;
    }
}
