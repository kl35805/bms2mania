package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class MixerTest {

    /** 양쪽이 같은 값인 소리. */
    private static Pcm constant(int frames, int value) {
        short[] samples = new short[frames * Pcm.CHANNELS];
        Arrays.fill(samples, (short) value);
        return new Pcm(samples);
    }

    private static SoundEvent at(long frame, int wav) {
        return new SoundEvent(frame, wav);
    }

    /** 왼쪽 채널만 뽑는다. */
    private static int[] left(Pcm pcm) {
        int[] left = new int[pcm.frames()];
        for (int i = 0; i < left.length; i++) {
            left[i] = pcm.samples()[i * Pcm.CHANNELS];
        }
        return left;
    }

    @Test
    void placesSoundAtItsFrame() {
        Pcm sound = new Pcm(new short[] { 1, 2, 3, 4 });

        Mixer.Result result = Mixer.mix(List.of(at(2, 1)), Map.of(1, sound));

        assertArrayEquals(new short[] { 0, 0, 0, 0, 1, 2, 3, 4 }, result.pcm().samples());
        assertEquals(1.0, result.gain());
        assertEquals(0.0, result.gainDb());
    }

    @Test
    void addsOverlappingSounds() {
        Mixer.Result result = Mixer.mix(List.of(at(0, 1), at(1, 2)),
                Map.of(1, constant(3, 100), 2, constant(3, 10)));

        assertArrayEquals(new int[] { 100, 110, 110, 10 }, left(result.pcm()));
    }

    @Test
    void sameSoundAgainCutsThePreviousOneWithAFade() {
        Pcm long1 = constant(1000, 6500);

        int[] left = left(Mixer.mix(List.of(at(0, 1), at(500, 1)), Map.of(1, long1)).pcm());

        assertEquals(1500, left.length);
        assertEquals(6500, left[500 - Mixer.FADE_FRAMES - 1]); // 줄이기 전
        assertEquals(6400, left[500 - Mixer.FADE_FRAMES]); // 64/65
        assertEquals(100, left[499]); // 1/65
        assertEquals(6500, left[500]); // 새로 울린 소리
    }

    @Test
    void differentSoundsDoNotCutEachOther() {
        int[] left = left(Mixer.mix(List.of(at(0, 1), at(2, 2)),
                Map.of(1, constant(4, 100), 2, constant(4, 10))).pcm());

        assertArrayEquals(new int[] { 100, 100, 110, 110, 10, 10 }, left);
    }

    @Test
    void soundThatEndsBeforeTheNextIsNotFaded() {
        int[] left = left(Mixer.mix(List.of(at(0, 1), at(10, 1)), Map.of(1, constant(4, 100))).pcm());

        assertArrayEquals(new int[] { 100, 100, 100, 100, 0, 0, 0, 0, 0, 0, 100, 100, 100, 100 }, left);
    }

    @Test
    void lowersTheWholeSongOnlyWhenItClips() {
        Mixer.Result result = Mixer.mix(List.of(at(0, 1), at(0, 2), at(10, 1)),
                Map.of(1, constant(2, 20000), 2, constant(1, 20000)));

        assertEquals(40000, result.peak());
        assertEquals(32767 / 40000.0, result.gain(), 1e-12);
        assertEquals(-1.74, result.gainDb(), 0.01);
        int[] left = left(result.pcm());
        assertEquals(32767, left[0]);
        assertEquals(16384, left[1]); // 20000 × 0.819… 다른 곳도 같은 비율
    }

    @Test
    void keepsLoudSongThatDoesNotClip() {
        Mixer.Result result = Mixer.mix(List.of(at(0, 1)), Map.of(1, constant(1, -32768)));

        assertEquals(1.0, result.gain());
        assertArrayEquals(new short[] { -32768, -32768 }, result.pcm().samples());
    }

    @Test
    void skipsEventsWithoutSound() {
        Mixer.Result result = Mixer.mix(List.of(at(0, 1), at(5, 9)), Map.of(1, constant(2, 7)));

        assertEquals(1, result.skipped());
        assertEquals(2, result.pcm().frames()); // 소리 없는 이벤트는 길이에 들어가지 않는다
    }

    @Test
    void noEventsMakeSilence() {
        Mixer.Result result = Mixer.mix(List.of(), Map.of());

        assertEquals(0, result.pcm().frames());
        assertEquals(1.0, result.gain());
    }

    @Test
    void rejectsSongsLongerThanTheLimit() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Mixer.mix(List.of(at(Mixer.MAX_FRAMES, 1)), Map.of(1, constant(1, 1))));

        assertTrue(e.getMessage().startsWith("song too long"), e.getMessage());
    }
}
