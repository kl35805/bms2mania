package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * {@code #WAV}에 적힌 이름으로 실제 소리 파일을 찾는다.
 * <ul>
 * <li>BMS 파일이 있는 폴더 기준 상대 경로다. {@code \}도 폴더 구분자로 본다.</li>
 * <li>대소문자는 구분하지 않는다. Windows에서 만든 곡을 다른 OS에서 열어도 찾도록 폴더 목록으로 찾는다.</li>
 * <li>적힌 파일이 없으면 이름이 같고 확장자만 다른 파일(wav, ogg, mp3, flac)을 쓴다.
 * 배포하면서 wav를 ogg로 바꾸고 BMS는 그대로 둔 곡이 많기 때문이다.</li>
 * </ul>
 * 한 곡 안에서만 쓴다. 폴더 목록을 한 번씩만 읽어 둔다.
 */
public final class KeysoundFinder {

    /** 대신 찾아볼 확장자 (앞쪽이 먼저). */
    static final List<String> EXTENSIONS = List.of("wav", "ogg", "mp3", "flac");

    /**
     * 찾은 결과.
     *
     * @param found     ID → 파일. 여러 ID가 같은 파일을 가리킬 수 있다.
     * @param missing   파일을 찾지 못한 ID → {@code #WAV}에 적힌 이름
     * @param undefined {@code #WAV} 정의가 없는 ID 수 (소리 없이 둔다)
     */
    public record Result(SortedMap<Integer, Path> found, SortedMap<Integer, String> missing, int undefined) {

        public Result {
            found = new TreeMap<>(found);
            missing = new TreeMap<>(missing);
        }
    }

    private final Path directory;
    /** 폴더 → (소문자 이름 → 실제 경로). */
    private final Map<Path, Map<String, Path>> indexes = new HashMap<>();

    /** @param bmsFile BMS 파일 경로. 이 파일이 있는 폴더를 기준으로 찾는다. */
    public KeysoundFinder(Path bmsFile) {
        Path parent = bmsFile.toAbsolutePath().getParent();
        this.directory = parent != null ? parent : bmsFile.toAbsolutePath();
    }

    /**
     * {@code ids} 각각을 {@code wavs} 정의로 찾는다.
     *
     * @throws IOException 폴더를 읽지 못했을 때
     */
    public Result find(Iterable<Integer> ids, Map<Integer, String> wavs) throws IOException {
        SortedMap<Integer, Path> found = new TreeMap<>();
        SortedMap<Integer, String> missing = new TreeMap<>();
        int undefined = 0;
        for (int id : ids) {
            String name = wavs.get(id);
            if (name == null || name.isBlank()) {
                undefined++;
                continue;
            }
            Optional<Path> file = find(name);
            if (file.isPresent()) {
                found.put(id, file.get());
            } else {
                missing.put(id, name.strip());
            }
        }
        return new Result(found, missing, undefined);
    }

    /**
     * {@code #WAV}에 적힌 이름 하나로 파일을 찾는다.
     *
     * @throws IOException 폴더를 읽지 못했을 때
     */
    public Optional<Path> find(String name) throws IOException {
        String[] parts = name.strip().replace('\\', '/').split("/+");
        if (parts.length == 0) {
            return Optional.empty(); // "/"처럼 구분자만 있는 이름
        }
        Path dir = directory;
        for (int i = 0; i < parts.length - 1; i++) {
            String part = parts[i];
            if (part.isEmpty() || part.equals(".")) {
                continue;
            }
            if (part.equals("..")) {
                dir = dir.getParent();
            } else {
                Path child = index(dir).get(lower(part));
                dir = child != null && Files.isDirectory(child) ? child : null;
            }
            if (dir == null) {
                return Optional.empty();
            }
        }
        String file = parts[parts.length - 1];
        if (file.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Path> index = index(dir);
        Path exact = index.get(lower(file));
        if (exact != null && Files.isRegularFile(exact)) {
            return Optional.of(exact);
        }
        int dot = file.lastIndexOf('.');
        String stem = dot > 0 ? file.substring(0, dot) : file;
        for (String extension : EXTENSIONS) {
            Path other = index.get(lower(stem + "." + extension));
            if (other != null && Files.isRegularFile(other)) {
                return Optional.of(other);
            }
        }
        return Optional.empty();
    }

    private Map<String, Path> index(Path dir) throws IOException {
        Map<String, Path> index = indexes.get(dir);
        if (index != null) {
            return index;
        }
        index = new HashMap<>();
        if (Files.isDirectory(dir)) {
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(dir)) {
                for (Path entry : entries) {
                    // 대소문자만 다른 파일이 여럿이면 처음 본 것을 쓴다
                    index.putIfAbsent(lower(entry.getFileName().toString()), entry);
                }
            } catch (UncheckedIOException e) {
                throw e.getCause();
            }
        }
        indexes.put(dir, index);
        return index;
    }

    private static String lower(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
