package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * 키음 파일을 여러 개 동시에 디코딩한다.
 * <p>
 * 같은 파일은 한 번만 디코딩하고, 그 파일을 가리키는 ID는 같은 {@link Pcm}을 함께 쓴다.
 * 디코딩에 실패한 파일은 모아서 알려 주고, 그 ID는 소리 없이 둔다.
 */
public final class KeysoundLoader {

    /**
     * 읽은 결과.
     *
     * @param sounds   ID → 소리
     * @param failures 디코딩하지 못한 파일 → 이유
     */
    public record Result(SortedMap<Integer, Pcm> sounds, Map<Path, String> failures) {

        public Result {
            sounds = new TreeMap<>(sounds);
            failures = Map.copyOf(failures);
        }

        /** 디코딩한 소리가 메모리에서 차지하는 크기 (바이트). 같은 소리는 한 번만 센다. */
        public long bytes() {
            return sounds.values().stream().distinct().mapToLong(Pcm::bytes).sum();
        }
    }

    private final AudioDecoder decoder;
    private final int threads;

    /** CPU 수만큼 동시에 디코딩한다. */
    public KeysoundLoader(AudioDecoder decoder) {
        this(decoder, Runtime.getRuntime().availableProcessors());
    }

    public KeysoundLoader(AudioDecoder decoder, int threads) {
        this.decoder = Objects.requireNonNull(decoder, "decoder");
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be positive: " + threads);
        }
        this.threads = threads;
    }

    /**
     * {@code files}의 파일을 디코딩한다.
     *
     * @throws InterruptedException 기다리는 중에 중단됐을 때. 남은 작업은 취소한다.
     */
    public Result load(Map<Integer, Path> files) throws InterruptedException {
        Set<Path> unique = new LinkedHashSet<>(files.values());
        Map<Path, Future<Pcm>> futures = new LinkedHashMap<>();
        Map<Path, Pcm> decoded = new LinkedHashMap<>();
        Map<Path, String> failures = new LinkedHashMap<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            try {
                for (Path file : unique) {
                    futures.put(file, executor.submit(() -> decoder.decode(file)));
                }
                for (Map.Entry<Path, Future<Pcm>> entry : futures.entrySet()) {
                    try {
                        decoded.put(entry.getKey(), entry.getValue().get());
                    } catch (ExecutionException e) {
                        failures.put(entry.getKey(), reason(e.getCause()));
                    }
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                throw e;
            }
        }
        SortedMap<Integer, Pcm> sounds = new TreeMap<>();
        files.forEach((id, file) -> {
            Pcm pcm = decoded.get(file);
            if (pcm != null) {
                sounds.put(id, pcm);
            }
        });
        return new Result(sounds, failures);
    }

    /** IOException은 메시지만 (ffmpeg 오류 줄), 그 밖의 예외는 종류도 함께. */
    private static String reason(Throwable cause) {
        String message = cause.getMessage();
        return cause instanceof IOException && message != null ? message : cause.toString();
    }
}
