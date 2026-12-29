package io.github.kl35805.bms2mania.audio;

import java.util.Arrays;
import java.util.Objects;

/**
 * 44.1kHz 16비트 스테레오 PCM. 왼쪽·오른쪽 샘플이 번갈아 들어 있다.
 * <p>
 * 키음 수천 개를 메모리에 올리므로 배열을 복사하지 않는다. 받은 배열은 바꾸지 않는다.
 *
 * @param samples 샘플 (왼쪽, 오른쪽, 왼쪽, …)
 */
public record Pcm(short[] samples) {

    /** 샘플링 레이트 (Hz). */
    public static final int SAMPLE_RATE = 44_100;

    /** 채널 수 (스테레오). */
    public static final int CHANNELS = 2;

    public Pcm {
        Objects.requireNonNull(samples, "samples");
        if (samples.length % CHANNELS != 0) {
            throw new IllegalArgumentException("samples must be stereo pairs: " + samples.length);
        }
    }

    /** 프레임 수 (왼쪽·오른쪽 한 쌍이 한 프레임). */
    public int frames() {
        return samples.length / CHANNELS;
    }

    /** 길이 (초). */
    public double seconds() {
        return (double) frames() / SAMPLE_RATE;
    }

    /** 메모리에서 차지하는 샘플 크기 (바이트). */
    public long bytes() {
        return (long) samples.length * Short.BYTES;
    }

    /** 적어도 {@code frames}만큼 길게 뒤에 무음을 붙인다. 이미 길면 그대로 돌려준다. */
    public Pcm atLeast(int frames) {
        if (frames() >= frames) {
            return this;
        }
        return new Pcm(Arrays.copyOf(samples, frames * CHANNELS));
    }
}
