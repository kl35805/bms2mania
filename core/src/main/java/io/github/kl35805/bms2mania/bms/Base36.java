package io.github.kl35805.bms2mania.bms;

/**
 * BMS에서 쓰는 2자리 36진수(00~ZZ) 변환.
 * <p>
 * #WAVxx 같은 정의 ID와 채널 데이터의 값은 0-9, A-Z로 이루어진 2자리 36진수다.
 * 대소문자는 구분하지 않는다. 표현 범위는 0(00) ~ 1295(ZZ)다.
 */
public final class Base36 {

    /** 2자리 36진수의 최댓값 (ZZ). */
    public static final int MAX = 36 * 36 - 1;

    private Base36() {
    }

    /**
     * 2자리 36진수 문자열을 정수로 바꾼다.
     *
     * @throws IllegalArgumentException 2글자가 아니거나 36진수 문자가 아닐 때
     */
    public static int parse(String text) {
        if (text == null || text.length() != 2) {
            throw new IllegalArgumentException("Base36 value must be 2 characters: " + text);
        }
        return digit(text.charAt(0)) * 36 + digit(text.charAt(1));
    }

    /** 정수(0~1295)를 2자리 대문자 36진수 문자열로 바꾼다. */
    public static String format(int value) {
        if (value < 0 || value > MAX) {
            throw new IllegalArgumentException("Base36 value out of range: " + value);
        }
        return toChar(value / 36) + "" + toChar(value % 36);
    }

    private static int digit(char c) {
        int d = Character.digit(c, 36);
        if (d < 0) {
            throw new IllegalArgumentException("Invalid base36 digit: " + c);
        }
        return d;
    }

    private static char toChar(int digit) {
        return Character.toUpperCase(Character.forDigit(digit, 36));
    }
}
