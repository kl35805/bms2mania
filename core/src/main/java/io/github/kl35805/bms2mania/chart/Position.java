package io.github.kl35805.bms2mania.chart;

import io.github.kl35805.bms2mania.bms.ChannelEvent;

/**
 * 채보 안의 위치: 마디 번호와 마디 안의 분수 위치({@code index / size}).
 * <p>
 * 분수는 생성할 때 기약분수로 줄인다. 그래서 {@code 1/2}와 {@code 2/4}는 같은 값이 되고,
 * {@link #equals}와 {@link #compareTo}가 서로 어긋나지 않는다.
 * 비교는 실수로 바꾸지 않고 정수 곱셈으로 해서 반올림 오차가 없다.
 *
 * @param measure 마디 번호 (0 이상)
 * @param index   분자 (0 이상, {@code size} 미만)
 * @param size    분모 (1 이상)
 */
public record Position(int measure, int index, int size) implements Comparable<Position> {

    public Position {
        if (measure < 0) {
            throw new IllegalArgumentException("measure must not be negative: " + measure);
        }
        if (size <= 0) {
            throw new IllegalArgumentException("size must be positive: " + size);
        }
        if (index < 0 || index >= size) {
            throw new IllegalArgumentException("index out of range: " + index + "/" + size);
        }
        int divisor = gcd(index, size);
        index /= divisor;
        size /= divisor;
    }

    /** 마디의 시작 위치. */
    public static Position start(int measure) {
        return new Position(measure, 0, 1);
    }

    /** 채널 이벤트가 놓인 위치. */
    public static Position of(ChannelEvent event) {
        return new Position(event.measure(), event.index(), event.size());
    }

    /** 마디 안에서의 위치를 0 이상 1 미만의 실수로 돌려준다. */
    public double fraction() {
        return (double) index / size;
    }

    @Override
    public int compareTo(Position other) {
        if (measure != other.measure) {
            return Integer.compare(measure, other.measure);
        }
        // a/b와 c/d 비교 → a×d와 c×b 비교 (long으로 넘침 방지)
        return Long.compare((long) index * other.size, (long) other.index * size);
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return a;
    }
}
