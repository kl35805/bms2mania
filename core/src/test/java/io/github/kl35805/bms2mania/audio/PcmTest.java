package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class PcmTest {

    @Test
    void atLeastAddsSilenceAtTheEnd() {
        Pcm pcm = new Pcm(new short[] { 1, 2 });

        assertArrayEquals(new short[] { 1, 2, 0, 0, 0, 0 }, pcm.atLeast(3).samples());
    }

    @Test
    void atLeastKeepsLongerSound() {
        Pcm pcm = new Pcm(new short[] { 1, 2, 3, 4 });

        assertSame(pcm, pcm.atLeast(2));
        assertSame(pcm, pcm.atLeast(1));
    }
}
