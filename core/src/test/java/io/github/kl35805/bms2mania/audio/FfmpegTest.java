package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;

import org.junit.jupiter.api.Test;

/** ffmpeg 없이도 도는 테스트. 실제 ffmpeg가 필요한 테스트는 {@link FfmpegDecoderTest}. */
class FfmpegTest {

    @Test
    void missingExecutableFails() {
        assertThrows(IOException.class, () -> new Ffmpeg("no-such-ffmpeg-bms2mania").version());
    }

    @Test
    void blankExecutableIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Ffmpeg(" "));
    }
}
