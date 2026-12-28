package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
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

    // ---- 묶음 ----

    private static List<Path> paths(int count) {
        return IntStream.range(0, count).mapToObj(i -> Path.of(i + ".wav")).toList();
    }

    private static List<Integer> sizes(List<List<Path>> batches) {
        return batches.stream().map(List::size).toList();
    }

    @Test
    void batchesSpreadOverThreads() {
        assertEquals(List.of(3, 3, 3, 1), sizes(KeysoundLoader.batches(paths(10), 4)));
        assertEquals(List.of(1, 1), sizes(KeysoundLoader.batches(paths(2), 8)));
        assertEquals(List.of(), sizes(KeysoundLoader.batches(paths(0), 8)));
    }

    @Test
    void batchesAreCapped() {
        List<List<Path>> batches = KeysoundLoader.batches(paths(1000), 8);

        assertEquals(20, batches.size());
        assertEquals(KeysoundLoader.MAX_BATCH, batches.getFirst().size());
    }

    /** decodeAll은 broken이 섞이면 통째로 실패하는 가짜 디코더. 부른 횟수를 센다. */
    private static final class BatchDecoder implements AudioDecoder {

        final AtomicInteger singles = new AtomicInteger();
        final List<Integer> batchSizes = new ArrayList<>();

        @Override
        public Pcm decode(Path file) throws IOException {
            singles.incrementAndGet();
            return fake(file);
        }

        @Override
        public synchronized List<Pcm> decodeAll(List<Path> files) throws IOException {
            batchSizes.add(files.size());
            if (files.contains(BROKEN)) {
                throw new IOException("ffmpeg failed (exit 1): somewhere");
            }
            List<Pcm> sounds = new ArrayList<>();
            for (Path file : files) {
                sounds.add(fake(file));
            }
            return sounds;
        }
    }

    @Test
    void decodesInBatches() throws InterruptedException {
        BatchDecoder decoder = new BatchDecoder();

        KeysoundLoader.Result result = new KeysoundLoader(decoder, 1).load(Map.of(1, KICK, 2, SNARE));

        assertEquals(List.of(2), decoder.batchSizes);
        assertEquals(0, decoder.singles.get());
        assertEquals(Set.of(1, 2), result.sounds().keySet());
    }

    @Test
    void failedBatchIsRetriedFileByFile() throws InterruptedException {
        BatchDecoder decoder = new BatchDecoder();

        KeysoundLoader.Result result = new KeysoundLoader(decoder, 1).load(Map.of(1, KICK, 2, BROKEN, 3, SNARE));

        assertEquals(3, decoder.singles.get());
        assertEquals(Set.of(1, 3), result.sounds().keySet());
        // 묶음의 오류가 아니라 그 파일을 따로 읽었을 때의 오류를 알려 준다
        assertEquals(Map.of(BROKEN, "ffmpeg failed (exit 1): Invalid data"), result.failures());
    }
}
