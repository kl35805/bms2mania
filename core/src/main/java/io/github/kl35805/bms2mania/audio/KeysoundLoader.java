package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * 키음 파일을 여러 개 동시에 디코딩한다.
 * <p>
 * 파일을 묶음으로 나눠 묶음마다 {@link AudioDecoder#decodeAll}을 부르고, 묶음 여러 개를 동시에 돌린다.
 * 묶음이 실패하면 어느 파일 때문인지 알 수 없으므로 그 묶음만 한 파일씩 다시 디코딩한다.
 * 같은 파일은 한 번만 디코딩하고, 그 파일을 가리키는 ID는 같은 {@link Pcm}을 함께 쓴다.
 * 디코딩에 실패한 파일은 모아서 알려 주고, 그 ID는 소리 없이 둔다.
 */
public final class KeysoundLoader {

    /** 묶음 하나에 넣는 최대 파일 수. */
    static final int MAX_BATCH = 50;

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

    /** 묶음 하나의 결과. */
    private record Batch(Map<Path, Pcm> decoded, Map<Path, String> failures) {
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
        List<Path> unique = List.copyOf(new LinkedHashSet<>(files.values()));
        Map<Path, Pcm> decoded = new HashMap<>();
        Map<Path, String> failures = new LinkedHashMap<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            List<Future<Batch>> futures = new ArrayList<>();
            for (List<Path> batch : batches(unique, threads)) {
                futures.add(executor.submit(() -> decode(batch)));
            }
            try {
                for (Future<Batch> future : futures) {
                    Batch batch = future.get();
                    decoded.putAll(batch.decoded());
                    failures.putAll(batch.failures());
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                throw e;
            } catch (ExecutionException e) {
                throw new IllegalStateException(e.getCause()); // decode는 예외를 모두 잡으므로 오지 않는다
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

    /**
     * 스레드마다 일이 고르게 가도록, 묶음 크기를 {@code 파일 수 / 스레드 수}(올림)로 하되
     * {@link #MAX_BATCH}를 넘지 않게 나눈다.
     */
    static List<List<Path>> batches(List<Path> files, int threads) {
        int size = Math.clamp((files.size() + threads - 1) / threads, 1, MAX_BATCH);
        List<List<Path>> batches = new ArrayList<>();
        for (int from = 0; from < files.size(); from += size) {
            batches.add(files.subList(from, Math.min(files.size(), from + size)));
        }
        return batches;
    }

    private Batch decode(List<Path> batch) {
        Map<Path, Pcm> decoded = new LinkedHashMap<>();
        Map<Path, String> failures = new LinkedHashMap<>();
        try {
            List<Pcm> sounds = decoder.decodeAll(batch);
            for (int i = 0; i < batch.size(); i++) {
                decoded.put(batch.get(i), sounds.get(i));
            }
            return new Batch(decoded, failures);
        } catch (IOException | RuntimeException e) {
            // 어느 파일이 문제인지 모르므로 한 파일씩 다시 읽는다
        }
        for (Path file : batch) {
            if (Thread.currentThread().isInterrupted()) {
                break; // 취소됐으면 남은 파일은 띄우지 않는다
            }
            try {
                decoded.put(file, decoder.decode(file));
            } catch (IOException | RuntimeException e) {
                failures.put(file, reason(e));
            }
        }
        return new Batch(decoded, failures);
    }

    /** IOException은 메시지만 (ffmpeg 오류 줄), 그 밖의 예외는 종류도 함께. */
    private static String reason(Exception cause) {
        String message = cause.getMessage();
        return cause instanceof IOException && message != null ? message : cause.toString();
    }
}
