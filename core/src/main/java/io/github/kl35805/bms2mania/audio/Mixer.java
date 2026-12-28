package io.github.kl35805.bms2mania.audio;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 키음을 제자리에 놓고 더해 음원 하나로 만든다.
 * <ul>
 * <li>choke: 같은 키음이 다시 울리면 앞 소리는 그 직전에 끊는다.
 * 끊는 곳은 {@link #FADE_FRAMES}만큼 줄여 가며 끊어 "틱" 소리를 막는다.</li>
 * <li>더하기는 {@code int}로 하고, 피크가 16비트를 넘을 때만 곡 전체를
 * 같은 비율로 줄인다. 넘지 않으면 원래 크기 그대로다.</li>
 * <li>길이는 마지막 소리가 끝나는 곳까지다.</li>
 * </ul>
 */
public final class Mixer {

    /** choke로 끊을 때 줄여 가는 길이 (약 1.5ms). */
    static final int FADE_FRAMES = 64;

    /** 음원의 최대 길이 (20분). 넘으면 메모리를 아끼려고 만들지 않는다. */
    static final long MAX_FRAMES = 20L * 60 * Pcm.SAMPLE_RATE;

    /**
     * 합친 결과.
     *
     * @param pcm     합친 음원
     * @param peak    줄이기 전 가장 큰 크기 (16비트 기준, 32767을 넘을 수 있다)
     * @param gain    곡 전체에 곱한 비율 (1이면 줄이지 않음)
     * @param skipped 소리가 없어 건너뛴 이벤트 수 (못 찾았거나 디코딩하지 못한 키음)
     */
    public record Result(Pcm pcm, int peak, double gain, int skipped) {

        /** 줄인 정도 (dB). 줄이지 않았으면 0. */
        public double gainDb() {
            return 20 * Math.log10(gain);
        }
    }

    private Mixer() {
    }

    /**
     * {@code events}(프레임 순)의 키음을 {@code sounds}에서 찾아 합친다.
     *
     * @throws IllegalArgumentException 음원이 {@link #MAX_FRAMES}보다 길 때
     */
    public static Result mix(List<SoundEvent> events, Map<Integer, Pcm> sounds) {
        long[] ends = ends(events, sounds);
        long length = 0;
        for (long end : ends) {
            length = Math.max(length, end);
        }
        if (length > MAX_FRAMES) {
            throw new IllegalArgumentException("song too long: " + length / Pcm.SAMPLE_RATE + "s");
        }

        int[] sum = new int[(int) length * Pcm.CHANNELS];
        int skipped = 0;
        for (int i = 0; i < events.size(); i++) {
            SoundEvent event = events.get(i);
            Pcm sound = sounds.get(event.wav());
            if (sound == null) {
                skipped++;
                continue;
            }
            add(sum, sound, event.frame(), ends[i]);
        }

        int max = 0;
        int min = 0;
        for (int value : sum) {
            max = Math.max(max, value);
            min = Math.min(min, value);
        }
        int peak = Math.max(max, -min);
        double gain = Math.min(1.0, Math.min(
                max > 0 ? Short.MAX_VALUE / (double) max : 1.0,
                min < 0 ? -Short.MIN_VALUE / (double) -min : 1.0));

        short[] samples = new short[sum.length];
        for (int i = 0; i < sum.length; i++) {
            samples[i] = (short) (gain == 1.0 ? sum[i] : Math.round(sum[i] * gain));
        }
        return new Result(new Pcm(samples), peak, gain, skipped);
    }

    /**
     * 이벤트마다 소리가 끝나는 프레임. 같은 키음이 다시 울리면 그 프레임에서 끝난다.
     * 소리가 없는 이벤트는 0으로 두어 음원 길이에 넣지 않는다.
     */
    private static long[] ends(List<SoundEvent> events, Map<Integer, Pcm> sounds) {
        long[] ends = new long[events.size()];
        Map<Integer, Long> next = new HashMap<>(); // 키음 → 뒤에서 가장 가까운 시작 프레임
        for (int i = events.size() - 1; i >= 0; i--) {
            SoundEvent event = events.get(i);
            Pcm sound = sounds.get(event.wav());
            if (sound != null) {
                long end = event.frame() + sound.frames();
                Long again = next.get(event.wav());
                ends[i] = again == null ? end : Math.min(end, again);
            }
            next.put(event.wav(), event.frame());
        }
        return ends;
    }

    /** {@code start}부터 {@code end} 직전까지 더한다. 원래 길이보다 짧게 끊기면 끝을 줄여 간다. */
    private static void add(int[] sum, Pcm sound, long start, long end) {
        short[] samples = sound.samples();
        int frames = (int) (end - start);
        boolean cut = frames < sound.frames();
        int fade = cut ? Math.min(FADE_FRAMES, frames) : 0;
        int offset = (int) start * Pcm.CHANNELS;
        for (int frame = 0; frame < frames; frame++) {
            int left = frames - frame; // 끝까지 남은 프레임 (1 이상)
            double k = left <= fade ? (double) left / (fade + 1) : 1.0;
            for (int channel = 0; channel < Pcm.CHANNELS; channel++) {
                int at = frame * Pcm.CHANNELS + channel;
                int value = samples[at];
                sum[offset + at] += k == 1.0 ? value : (int) Math.round(value * k);
            }
        }
    }
}
