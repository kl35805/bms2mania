package io.github.kl35805.bms2mania.table;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import tools.jackson.databind.json.JsonMapper;

/**
 * 받은 난이도표를 파일로 저장한다. 표마다 {@code <기호>.json} 하나.
 * <p>
 * 형식은 표 data와 같은 배열(md5, sha256, level, title, artist)이라
 * {@link TableParser#parseData}로 다시 읽는다.
 * 레벨은 표에 적힌 원문 그대로 저장한다. 제외 규칙은 색인할 때 적용한다.
 * 마지막 동기화 시각은 파일 수정 시각이다.
 */
public final class TableCache {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final Path dir;

    public TableCache(Path dir) {
        this.dir = Objects.requireNonNull(dir);
    }

    /** 기본 위치: 사용자 홈 폴더의 {@code .bms2mania/tables}. */
    public static TableCache inUserHome() {
        return new TableCache(Path.of(System.getProperty("user.home"), ".bms2mania", "tables"));
    }

    /** 표의 캐시 파일. */
    public Path file(BuiltInTable table) {
        return dir.resolve(table.symbol() + ".json");
    }

    /**
     * 캐시를 읽는다. 없으면 빈 값.
     *
     * @throws IllegalArgumentException 캐시 파일이 깨진 경우
     */
    public Optional<List<TableEntry>> load(BuiltInTable table) throws IOException {
        Path file = file(table);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        return Optional.of(TableParser.parseData(Files.readString(file)));
    }

    /** 캐시를 저장한다. 임시 파일에 먼저 쓴 뒤 옮기므로, 실패해도 기존 캐시가 깨지지 않는다. */
    public void save(BuiltInTable table, List<TableEntry> entries) throws IOException {
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir, table.symbol() + "-", ".tmp");
        try {
            Files.writeString(temp, MAPPER.writeValueAsString(entries.stream().map(TableCache::toMap).toList()));
            Files.move(temp, file(table), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** 마지막 동기화 시각. 캐시가 없으면 빈 값. */
    public Optional<Instant> lastSynced(BuiltInTable table) throws IOException {
        Path file = file(table);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        return Optional.of(Files.getLastModifiedTime(file).toInstant());
    }

    /** 없는 해시는 빼고 저장한다. */
    private static Map<String, String> toMap(TableEntry entry) {
        Map<String, String> map = new LinkedHashMap<>();
        if (entry.md5() != null) {
            map.put("md5", entry.md5());
        }
        if (entry.sha256() != null) {
            map.put("sha256", entry.sha256());
        }
        map.put("level", entry.level());
        map.put("title", entry.title());
        map.put("artist", entry.artist());
        return map;
    }
}
