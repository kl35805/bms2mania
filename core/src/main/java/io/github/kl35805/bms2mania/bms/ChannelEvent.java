package io.github.kl35805.bms2mania.bms;

import java.util.Locale;
import java.util.Objects;

/**
 * 채널 데이터 한 칸에 놓인 오브젝트 하나.
 * <p>
 * {@code #00111:00000001}은 마디 1의 채널 11을 4칸으로 나누고, 4번째 칸(index 3)에 01을 놓는다는 뜻이다.
 * 위치는 실수로 바꾸지 않고 {@code index / size} 분수 그대로 보관해서 반올림 오차를 막는다.
 * 값은 채널에 따라 {@link IdBase}(36진수 또는 62진수) 또는 16진수(ch03)로 해석한 정수이며,
 * 00(빈 칸)은 이벤트로 만들지 않는다.
 *
 * @param measure 마디 번호 (0~999)
 * @param channel 채널 (2자리, 대문자로 정규화. 예: "11")
 * @param index   마디 안에서의 칸 번호 (0부터)
 * @param size    마디를 나눈 칸 수
 * @param value   오브젝트 값 (1~3843, 36진수면 1~1295)
 */
public record ChannelEvent(int measure, String channel, int index, int size, int value) {

    /** 마디 번호의 최댓값. 마디는 3자리 10진수로 적는다. */
    public static final int MAX_MEASURE = 999;

    public ChannelEvent {
        if (measure < 0 || measure > MAX_MEASURE) {
            throw new IllegalArgumentException("measure out of range: " + measure);
        }
        Objects.requireNonNull(channel, "channel");
        Base36.parse(channel); // 2자리 36진수 문자인지 검사
        channel = channel.toUpperCase(Locale.ROOT);
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive: " + size);
        }
        if (index < 0 || index >= size) {
            throw new IllegalArgumentException("index out of range: " + index + "/" + size);
        }
        if (value < 1 || value > IdBase.BASE62.max()) {
            throw new IllegalArgumentException("value out of range: " + value);
        }
    }

    /** 마디 안에서의 위치를 0 이상 1 미만의 실수로 돌려준다. */
    public double fraction() {
        return (double) index / size;
    }
}
