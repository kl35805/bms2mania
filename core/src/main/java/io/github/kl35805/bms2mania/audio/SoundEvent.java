package io.github.kl35805.bms2mania.audio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import io.github.kl35805.bms2mania.chart.Chart;
import io.github.kl35805.bms2mania.chart.Note;
import io.github.kl35805.bms2mania.chart.Position;
import io.github.kl35805.bms2mania.chart.Sound;
import io.github.kl35805.bms2mania.chart.Timing;

/**
 * 음원에서 키음 하나가 시작하는 곳.
 *
 * @param frame 시작 프레임 (곡 시작이 0, {@link Pcm#SAMPLE_RATE} 기준)
 * @param wav   키음 값 ({@code #WAVxx}의 xx)
 */
public record SoundEvent(long frame, int wav) {

    public SoundEvent {
        if (frame < 0) {
            throw new IllegalArgumentException("frame must not be negative: " + frame);
        }
    }

    /**
     * 채보에서 소리를 내는 곳을 모두 모은다 (프레임, 키음 값 순).
     * <ul>
     * <li>BGM, 노트, 롱노트 시작, 버린 스크래치. 롱노트 끝은 소리를 내지 않는다.</li>
     * <li>노트 추출에서 겹쳐 빠진 노트는 소리도 없다.</li>
     * <li>같은 프레임에 같은 키음이 여러 번이면 한 번만 남긴다.</li>
     * </ul>
     * 시각은 ms로 자르지 않고 프레임으로 반올림한다.
     */
    public static List<SoundEvent> of(Chart chart) {
        Timing timing = chart.timing();
        List<SoundEvent> events = new ArrayList<>();
        for (Sound sound : chart.bgm()) {
            events.add(new SoundEvent(frameAt(timing, sound.position()), sound.wav()));
        }
        for (Note note : chart.notes()) {
            events.add(new SoundEvent(frameAt(timing, note.position()), note.wav()));
        }
        for (Sound sound : chart.scratch()) {
            events.add(new SoundEvent(frameAt(timing, sound.position()), sound.wav()));
        }
        return events.stream()
                .distinct()
                .sorted(Comparator.comparingLong(SoundEvent::frame).thenComparingInt(SoundEvent::wav))
                .toList();
    }

    /** 위치의 시작 프레임. 같은 위치의 STOP보다 먼저 울린다. */
    static long frameAt(Timing timing, Position position) {
        return Math.round(timing.millisAt(position) * Pcm.SAMPLE_RATE / 1000.0);
    }
}
