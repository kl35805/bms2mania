package io.github.kl35805.bms2mania.bms;

/**
 * 정의 번호({@code #WAVxx} 등)와 채널 데이터 값을 적는 2자리 진법.
 * <ul>
 * <li>{@link #BASE36}: 기본. 0-9, A-Z. 대소문자를 구분하지 않는다. 0~1295</li>
 * <li>{@link #BASE62}: {@code #BASE 62}. 0-9, A-Z, a-z. 대소문자를 구분한다.
 * {@code 0A}와 {@code 0a}는 다른 번호다. 0~3843</li>
 * </ul>
 * 채널 번호({@code 11} 등)와 ch03(16진수 BPM)은 진법과 관계없다.
 */
public enum IdBase {

    /** 2자리 36진수. */
    BASE36(36),

    /** 2자리 62진수 ({@code #BASE 62}). */
    BASE62(62);

    private static final String DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    private final int radix;

    IdBase(int radix) {
        this.radix = radix;
    }

    /**
     * {@code #BASE} 헤더 값으로 진법을 고른다. {@code 62}만 62진수이고, 없거나 다른 값이면
     * 36진수다(beatoraja, OpenLR2와 같음).
     */
    public static IdBase of(String header) {
        return header != null && header.strip().equals("62") ? BASE62 : BASE36;
    }

    /** 진법 (36 또는 62). */
    public int radix() {
        return radix;
    }

    /** 2자리로 적을 수 있는 최댓값 (36진수 1295, 62진수 3843). */
    public int max() {
        return radix * radix - 1;
    }

    /**
     * 2자리 문자열을 정수로 바꾼다.
     *
     * @throws IllegalArgumentException 2글자가 아니거나 이 진법의 숫자가 아닐 때
     */
    public int parse(String text) {
        if (this == BASE36) {
            return Base36.parse(text);
        }
        if (text == null || text.length() != 2) {
            throw new IllegalArgumentException("Base62 value must be 2 characters: " + text);
        }
        return digit(text.charAt(0)) * radix + digit(text.charAt(1));
    }

    /** 정수를 2자리 문자열로 바꾼다. 36진수는 대문자로 쓴다. */
    public String format(int value) {
        if (this == BASE36) {
            return Base36.format(value);
        }
        if (value < 0 || value > max()) {
            throw new IllegalArgumentException("Base62 value out of range: " + value);
        }
        return DIGITS.charAt(value / radix) + "" + DIGITS.charAt(value % radix);
    }

    private static int digit(char c) {
        int d = DIGITS.indexOf(c);
        if (d < 0) {
            throw new IllegalArgumentException("Invalid base62 digit: " + c);
        }
        return d;
    }
}
