package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 실제 ffmpeg로 mp3를 만든다. {@code gradlew ffmpegTest}로만 실행한다. */
@Tag("ffmpeg")
class Mp3EncoderTest {

    private static final Ffmpeg FFMPEG = new Ffmpeg(System.getProperty("bms2mania.ffmpeg", "ffmpeg"));

    /** 2초 무음 가운데(1초)에 짧은 소리 하나. */
    private static Pcm click() {
        short[] samples = new short[2 * Pcm.SAMPLE_RATE * Pcm.CHANNELS];
        for (int frame = Pcm.SAMPLE_RATE; frame < Pcm.SAMPLE_RATE + 50; frame++) {
            samples[frame * 2] = 20000;
            samples[frame * 2 + 1] = 20000;
        }
        return new Pcm(samples);
    }

    @Test
    void encodesMp3ThatDecodesBackInPlace(@TempDir Path dir) throws IOException {
        byte[] mp3 = new Mp3Encoder(FFMPEG).encode(click());

        // 192kbps × 2초 ≈ 48KB
        assertTrue(mp3.length > 40_000 && mp3.length < 60_000, "bytes: " + mp3.length);
        Path file = Files.write(dir.resolve("click.mp3"), mp3);
        Pcm decoded = new FfmpegDecoder(FFMPEG).decode(file);
        // LAME 헤더를 읽는 ffmpeg는 인코더 지연을 빼므로 길이와 위치가 그대로다
        assertEquals(2 * Pcm.SAMPLE_RATE, decoded.frames());
        assertEquals(Pcm.SAMPLE_RATE, onset(decoded));
    }

    @Test
    void rejectsEmptySound() {
        assertThrows(IllegalArgumentException.class, () -> new Mp3Encoder(FFMPEG).encode(new Pcm(new short[0])));
    }

    private static int onset(Pcm pcm) {
        short[] samples = pcm.samples();
        for (int frame = 0; frame < pcm.frames(); frame++) {
            if (Math.abs(samples[frame * 2]) > 5000) {
                return frame;
            }
        }
        return -1;
    }
}
