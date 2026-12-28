package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class KeysoundLoaderTest {

    private static final Path KICK = Path.of("kick.wav");
    private static final Path SNARE = Path.of("snare.wav");
    private static final Path BROKEN = Path.of("broken.wav");

    /** 파일 이름 길이만큼 프레임이 있는 가짜 소리. broken은 실패한다. */
    private static Pcm fake(Path file) throws IOException {
        if (file.equals(BROKEN)) {
            throw new IOException("ffmpeg failed (exit 1): Invalid data");
        }
        return new Pcm(new short[file.toString().length() * Pcm.CHANNELS]);
    }

    @Test
    void decodesEachFileOnce() throws InterruptedException {
        Set<Path> seen = ConcurrentHashMap.newKeySet();
        AtomicInteger calls = new AtomicInteger();
        KeysoundLoader loader = new KeysoundLoader(file -> {
            calls.incrementAndGet();
            seen.add(file);
            return fake(file);
        }, 4);

        KeysoundLoader.Result result = loader.load(Map.of(1, KICK, 2, KICK, 3, SNARE));

        assertEquals(2, calls.get());
        assertEquals(Set.of(KICK, SNARE), seen);
        assertSame(result.sounds().get(1), result.sounds().get(2));
        assertEquals(9, result.sounds().get(3).frames());
    }

    @Test
    void collectsFailures() throws InterruptedException {
        KeysoundLoader.Result result = new KeysoundLoader(KeysoundLoaderTest::fake, 2)
                .load(Map.of(1, KICK, 2, BROKEN));

        assertEquals(Set.of(1), result.sounds().keySet());
        assertEquals(Map.of(BROKEN, "ffmpeg failed (exit 1): Invalid data"), result.failures());
    }

    @Test
    void unexpectedExceptionsAreFailuresToo() throws InterruptedException {
        KeysoundLoader.Result result = new KeysoundLoader(file -> {
            throw new IllegalStateException("boom");
        }, 1).load(Map.of(1, KICK));

        assertEquals(Map.of(KICK, "java.lang.IllegalStateException: boom"), result.failures());
    }

    @Test
    void countsSharedSoundOnce() throws InterruptedException {
        KeysoundLoader.Result result = new KeysoundLoader(KeysoundLoaderTest::fake, 2)
                .load(Map.of(1, KICK, 2, KICK));

        // kick.wav = 8프레임 × 2채널 × 2바이트
        assertEquals(32, result.bytes());
    }

    @Test
    void rejectsZeroThreads() {
        assertThrows(IllegalArgumentException.class, () -> new KeysoundLoader(KeysoundLoaderTest::fake, 0));
    }
}
