package io.github.kl35805.bms2mania.chart;

import java.util.Objects;

/**
 * 노트가 아닌 소리 하나: BGM 채널(01)의 오브젝트나 버린 스크래치 노트.
 * osu!에는 노트로 나오지 않지만 키음은 음원에 넣어야 하므로 위치와 키음 값을 남긴다.
 *
 * @param position 위치
 * @param wav      키음 값 ({@code #WAVxx}의 xx)
 */
public record Sound(Position position, int wav) {

    public Sound {
        Objects.requireNonNull(position, "position");
        if (wav <= 0) {
            throw new IllegalArgumentException("wav must be positive: " + wav);
        }
    }
}
