package io.github.kl35805.bms2mania.library;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.RandomSelection;

/**
 * 스캔 결과({@link Library})를 JSON 파일 하나로 저장한다.
 * <p>
 * 등록 폴더 목록과 파일별 크기·수정 시각·채보 정보를 담는다. 파일은 UTF-8로 쓰므로
 * 일본어·한국어 경로도 그대로 보관된다.
 * 형식이 바뀌면 {@link #VERSION}을 올리고, 버전이 다른 캐시는 깨진 캐시로 본다.
 */
public final class LibraryCache {

    /** 캐시 형식 버전. */
    static final int VERSION = 1;

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final Path file;

    public LibraryCache(Path file) {
        this.file = Objects.requireNonNull(file);
    }

    /** 기본 위치: 사용자 홈 폴더의 {@code .bms2mania/library.json}. */
    public static LibraryCache inUserHome() {
        return new LibraryCache(Path.of(System.getProperty("user.home"), ".bms2mania", "library.json"));
    }

    /** 캐시 파일 경로. */
    public Path file() {
        return file;
    }

    /**
     * 캐시를 읽는다. 없으면 빈 목록.
     *
     * @throws IllegalArgumentException 캐시 파일이 깨졌거나 형식 버전이 다른 경우
     */
    public Library load() throws IOException {
        if (!Files.exists(file)) {
            return Library.empty();
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readString(file));
        } catch (JacksonException | CharacterCodingException e) {
            throw new IllegalArgumentException("invalid library cache: " + file, e);
        }
        if (root.path("version").asInt(-1) != VERSION) {
            throw new IllegalArgumentException("unsupported library cache version: " + root.path("version"));
        }
        List<Path> roots = new ArrayList<>();
        for (JsonNode node : array(root, "roots")) {
            roots.add(path(node));
        }
        List<LibraryFile> files = new ArrayList<>();
        for (JsonNode node : array(root, "files")) {
            files.add(libraryFile(node));
        }
        return new Library(roots, files);
    }

    /** 캐시를 저장한다. 임시 파일에 먼저 쓴 뒤 옮기므로, 실패해도 기존 캐시가 깨지지 않는다. */
    public void save(Library library) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir, "library-", ".tmp");
        try {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("version", VERSION);
            root.put("roots", library.roots().stream().map(Path::toString).toList());
            root.put("files", library.files().stream().map(LibraryCache::toMap).toList());
            Files.writeString(temp, MAPPER.writeValueAsString(root));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static Map<String, Object> toMap(LibraryFile file) {
        LibraryEntry entry = file.entry();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("path", entry.path().toString());
        map.put("size", file.size());
        map.put("modified", file.modified());
        map.put("md5", entry.hash().md5());
        map.put("sha256", entry.hash().sha256());
        map.put("title", entry.title());
        map.put("artist", entry.artist());
        map.put("playLevel", entry.playLevel());
        map.put("sevenKey", entry.sevenKey());
        map.put("randomSelections", entry.randomSelections().stream().map(selection -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("lineNumber", selection.lineNumber());
            item.put("line", selection.line());
            item.put("value", selection.value());
            return item;
        }).toList());
        return map;
    }

    private static LibraryFile libraryFile(JsonNode node) {
        List<RandomSelection> selections = new ArrayList<>();
        for (JsonNode item : array(node, "randomSelections")) {
            selections.add(new RandomSelection(integer(item, "lineNumber"), string(item, "line"),
                    integer(item, "value")));
        }
        LibraryEntry entry = new LibraryEntry(path(node.path("path")),
                new ChartHash(string(node, "md5"), string(node, "sha256")),
                string(node, "title"), string(node, "artist"), string(node, "playLevel"),
                bool(node, "sevenKey"), selections);
        return new LibraryFile(entry, number(node, "size"), number(node, "modified"));
    }

    private static JsonNode array(JsonNode node, String key) {
        JsonNode value = node.path(key);
        if (!value.isArray()) {
            throw invalid(key);
        }
        return value;
    }

    private static String string(JsonNode node, String key) {
        JsonNode value = node.path(key);
        if (!value.isString()) {
            throw invalid(key);
        }
        return value.asString();
    }

    private static long number(JsonNode node, String key) {
        JsonNode value = node.path(key);
        if (!value.isIntegralNumber()) {
            throw invalid(key);
        }
        return value.asLong();
    }

    private static int integer(JsonNode node, String key) {
        JsonNode value = node.path(key);
        if (!value.isInt()) {
            throw invalid(key);
        }
        return value.asInt();
    }

    private static boolean bool(JsonNode node, String key) {
        JsonNode value = node.path(key);
        if (!value.isBoolean()) {
            throw invalid(key);
        }
        return value.asBoolean();
    }

    private static Path path(JsonNode node) {
        if (!node.isString()) {
            throw invalid("path");
        }
        try {
            return Path.of(node.asString());
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("invalid path in library cache: " + node.asString(), e);
        }
    }

    private static IllegalArgumentException invalid(String key) {
        return new IllegalArgumentException("invalid library cache field: " + key);
    }
}
