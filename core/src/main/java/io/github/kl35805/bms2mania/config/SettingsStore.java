package io.github.kl35805.bms2mania.config;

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
import java.util.Optional;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 설정({@link AppSettings})을 JSON 파일로 저장한다.
 * <p>
 * 파일은 UTF-8로 쓰므로 일본어·한국어 경로도 그대로 보관된다.
 * 파일이 없으면 기본값을 쓰고, 깨졌으면 예외를 던진다. 깨진 설정을 기본값으로 덮어쓰면
 * 등록해 둔 폴더 목록이 소리 없이 사라지므로, {@link #keepBroken()}으로 원본을 옮겨 둔 뒤 새로 시작한다.
 */
public final class SettingsStore {

    /** 설정 형식 버전. */
    static final int VERSION = 1;

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final Path file;

    public SettingsStore(Path file) {
        this.file = Objects.requireNonNull(file);
    }

    /** 기본 위치: 사용자 홈 폴더의 {@code .bms2mania/settings.json}. */
    public static SettingsStore inUserHome() {
        return new SettingsStore(Path.of(System.getProperty("user.home"), ".bms2mania", "settings.json"));
    }

    /** 설정 파일 경로. */
    public Path file() {
        return file;
    }

    /** 깨진 설정을 옮겨 둘 경로: 같은 폴더의 {@code <이름>.broken.json}. */
    public Path brokenFile() {
        String name = file.getFileName().toString();
        String base = name.endsWith(".json") ? name.substring(0, name.length() - ".json".length()) : name;
        return file.resolveSibling(base + ".broken.json");
    }

    /**
     * 설정을 읽는다. 파일이 없으면 기본값.
     * <p>
     * 출력 폴더와 ffmpeg 경로는 없어도 된다. 모르는 항목은 무시한다.
     *
     * @throws IllegalArgumentException 설정 파일이 깨졌거나 형식 버전이 다른 경우
     */
    public AppSettings load() throws IOException {
        if (!Files.exists(file)) {
            return AppSettings.defaults();
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readString(file));
        } catch (JacksonException | CharacterCodingException e) {
            throw new IllegalArgumentException("invalid settings: " + file, e);
        }
        if (root.path("version").asInt(-1) != VERSION) {
            throw new IllegalArgumentException("unsupported settings version: " + root.path("version"));
        }
        JsonNode folders = root.path("bmsFolders");
        if (!folders.isArray()) {
            throw invalid("bmsFolders");
        }
        List<Path> bmsFolders = new ArrayList<>();
        for (JsonNode folder : folders) {
            bmsFolders.add(path(folder, "bmsFolders"));
        }
        return new AppSettings(bmsFolders, optionalPath(root, "outputFolder"), optionalPath(root, "ffmpeg"));
    }

    /** 설정을 저장한다. 임시 파일에 먼저 쓴 뒤 옮기므로, 실패해도 기존 설정이 깨지지 않는다. */
    public void save(AppSettings settings) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir, "settings-", ".tmp");
        try {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("version", VERSION);
            root.put("bmsFolders", settings.bmsFolders().stream().map(Path::toString).toList());
            settings.outputFolder().ifPresent(folder -> root.put("outputFolder", folder.toString()));
            settings.ffmpeg().ifPresent(ffmpeg -> root.put("ffmpeg", ffmpeg.toString()));
            Files.writeString(temp, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(root));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * 깨진 설정 파일을 {@link #brokenFile()}로 옮긴다. 전에 옮겨 둔 파일이 있으면 덮어쓴다.
     *
     * @return 옮긴 경로
     */
    public Path keepBroken() throws IOException {
        return Files.move(file, brokenFile(), StandardCopyOption.REPLACE_EXISTING);
    }

    /** 없거나 {@code null}이면 빈 값. */
    private static Optional<Path> optionalPath(JsonNode root, String key) {
        JsonNode value = root.path(key);
        if (value.isMissingNode() || value.isNull()) {
            return Optional.empty();
        }
        return Optional.of(path(value, key));
    }

    private static Path path(JsonNode value, String key) {
        if (!value.isString()) {
            throw invalid(key);
        }
        try {
            return Path.of(value.asString());
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("invalid path in settings: " + value.asString(), e);
        }
    }

    private static IllegalArgumentException invalid(String key) {
        return new IllegalArgumentException("invalid settings field: " + key);
    }
}
