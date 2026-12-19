package io.github.kl35805.bms2mania.library;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * 등록한 BMS 폴더들을 재귀적으로 훑어 채보 목록을 만든다.
 * <p>
 * 확장자가 {@code .bms}, {@code .bme}, {@code .bml}인 파일을 대소문자 구분 없이 찾는다.
 * 폴더가 겹쳐도(한 폴더가 다른 폴더 안에 있어도) 같은 파일은 한 번만 읽는다.
 * <p>
 * 이전 스캔 결과를 주면 크기와 수정 시각이 같은 파일은 다시 읽지 않고 재사용한다.
 * 사라진 파일과 등록에서 뺀 폴더의 파일은 결과에서 빠진다.
 * <p>
 * 읽지 못한 파일이나 들어가지 못한 폴더는 건너뛰고 {@link Result#failures()}로 알린다.
 * 등록 폴더 자체가 없으면 조용히 0개로 끝내지 않고 예외를 던진다.
 */
public final class LibraryScanner {

    /** 스캔 대상 확장자 (소문자). */
    private static final List<String> EXTENSIONS = List.of(".bms", ".bme", ".bml");

    private LibraryScanner() {
    }

    /** 진행 상황 알림. 파일 하나를 처리할 때마다 부른다. */
    @FunctionalInterface
    public interface Progress {

        /** 알림을 받지 않는다. */
        Progress NONE = (done, total) -> {
        };

        /**
         * @param done  처리한 파일 수
         * @param total 찾은 파일 수
         */
        void update(int done, int total);
    }

    /** 채보 파일 하나를 읽는 방법. 테스트에서 읽기 실패를 흉내 낼 때 바꾼다. */
    @FunctionalInterface
    interface EntryReader {

        LibraryEntry read(Path path) throws IOException;
    }

    /**
     * 건너뛴 파일이나 폴더.
     *
     * @param path    경로
     * @param message 이유
     */
    public record Failure(Path path, String message) {

        public Failure {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(message, "message");
        }
    }

    /**
     * 스캔 결과.
     *
     * @param library  새 목록 (캐시에 저장할 값)
     * @param read     새로 읽은 파일 수
     * @param reused   이전 결과를 재사용한 파일 수
     * @param removed  이전 결과에 있었지만 빠진 파일 수 (지워졌거나 등록에서 뺀 폴더)
     * @param failures 건너뛴 파일·폴더 (경로 순서)
     */
    public record Result(Library library, int read, int reused, int removed, List<Failure> failures) {

        public Result {
            Objects.requireNonNull(library, "library");
            failures = List.copyOf(failures);
        }
    }

    /** 진행 알림 없이 스캔한다. */
    public static Result scan(List<Path> roots, Library previous) throws IOException {
        return scan(roots, previous, Progress.NONE);
    }

    /**
     * 등록 폴더들을 스캔한다.
     *
     * @param roots    등록 폴더
     * @param previous 이전 스캔 결과 (없으면 {@link Library#empty()})
     * @param progress 진행 알림
     * @throws NoSuchFileException   등록 폴더가 없을 때
     * @throws NotDirectoryException 등록 폴더가 폴더가 아닐 때
     */
    public static Result scan(List<Path> roots, Library previous, Progress progress) throws IOException {
        return scan(roots, previous, progress, LibraryEntry::read);
    }

    static Result scan(List<Path> roots, Library previous, Progress progress, EntryReader reader)
            throws IOException {
        List<Path> folders = checkRoots(roots);
        List<Failure> failures = new ArrayList<>();
        Map<Path, BasicFileAttributes> found = new TreeMap<>();
        for (Path folder : folders) {
            findCharts(folder, found, failures);
        }

        Map<Path, LibraryFile> cached = new HashMap<>();
        for (LibraryFile file : previous.files()) {
            cached.put(file.path(), file);
        }

        List<LibraryFile> files = new ArrayList<>(found.size());
        int read = 0;
        int reused = 0;
        int done = 0;
        for (Map.Entry<Path, BasicFileAttributes> chart : found.entrySet()) {
            Path path = chart.getKey();
            long size = chart.getValue().size();
            long modified = chart.getValue().lastModifiedTime().toMillis();
            LibraryFile old = cached.get(path);
            if (old != null && old.unchanged(size, modified)) {
                files.add(old);
                reused++;
            } else {
                try {
                    files.add(new LibraryFile(reader.read(path), size, modified));
                    read++;
                } catch (IOException | RuntimeException e) {
                    // 파일 하나 때문에 스캔 전체가 멈추지 않게 한다
                    failures.add(new Failure(path, e.toString()));
                }
            }
            progress.update(++done, found.size());
        }

        int removed = (int) cached.keySet().stream().filter(path -> !found.containsKey(path)).count();
        failures.sort(Comparator.comparing(Failure::path));
        return new Result(new Library(folders, files), read, reused, removed, failures);
    }

    /** 절대 경로로 바꾸고 중복을 없앤다. 없거나 폴더가 아니면 예외. */
    private static List<Path> checkRoots(List<Path> roots) throws IOException {
        Set<Path> folders = new LinkedHashSet<>();
        for (Path root : roots) {
            Path folder = root.toAbsolutePath().normalize();
            if (!Files.isDirectory(folder)) {
                if (Files.exists(folder)) {
                    throw new NotDirectoryException(folder.toString());
                }
                throw new NoSuchFileException(folder.toString());
            }
            folders.add(folder);
        }
        return List.copyOf(folders);
    }

    /** 폴더 아래의 채보 파일을 찾는다. 들어가지 못한 폴더나 파일은 실패로 기록하고 계속한다. */
    private static void findCharts(Path folder, Map<Path, BasicFileAttributes> found, List<Failure> failures)
            throws IOException {
        Files.walkFileTree(folder, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (attrs.isRegularFile() && isChart(file)) {
                    found.putIfAbsent(file, attrs);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException e) {
                failures.add(new Failure(file, e.toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException e) {
                if (e != null) {
                    // 폴더 안을 끝까지 읽지 못함 (도중에 지워졌거나 권한이 바뀜)
                    failures.add(new Failure(dir, e.toString()));
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static boolean isChart(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return EXTENSIONS.stream().anyMatch(name::endsWith);
    }
}
