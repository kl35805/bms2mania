package io.github.kl35805.bms2mania.table;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * 페이지 주소가 있는 표(sl, st, dy, dl)를 받아 캐시에 저장한다.
 * <p>
 * 받기에 실패하거나 받은 항목이 0개면 기존 캐시를 그대로 쓴다.
 * 사이트 오류로 빈 표가 와도 캐시를 덮어쓰지 않기 위해서다.
 * <p>
 * 새로 받지 않고 캐시를 먼저 쓰려면 {@link #loadAll()}을 쓴다. 캐시가 없는 표만 받는다.
 */
public final class TableSync {

    /** 표 하나의 동기화 결과. */
    public enum Status {
        /** 새로 받아 캐시에 저장함. */
        DOWNLOADED,
        /** 캐시를 씀 (받지 않았거나 받지 못함). */
        CACHED,
        /** 받지 못했고 캐시도 없음. */
        MISSING
    }

    /**
     * 표 하나의 동기화 결과.
     *
     * @param table   표
     * @param status  결과
     * @param entries 쓸 항목 (MISSING이면 빈 목록)
     * @param error   실패 이유 (없으면 빈 문자열)
     */
    public record Result(BuiltInTable table, Status status, List<TableEntry> entries, String error) {

        public Result {
            Objects.requireNonNull(table);
            Objects.requireNonNull(status);
            entries = List.copyOf(entries);
            Objects.requireNonNull(error);
        }
    }

    private final TableDownloader downloader;
    private final TableCache cache;

    public TableSync(TableDownloader downloader, TableCache cache) {
        this.downloader = Objects.requireNonNull(downloader);
        this.cache = Objects.requireNonNull(cache);
    }

    /** 페이지 주소가 있는 표를 표 순서대로 하나씩 동기화한다. */
    public List<Result> syncAll() {
        return forEachTable(this::sync);
    }

    /** 페이지 주소가 있는 표를 표 순서대로 불러온다. 캐시가 있으면 캐시를 쓰고, 없는 표만 받는다. */
    public List<Result> loadAll() {
        return forEachTable(this::load);
    }

    /** 표 하나를 불러온다. 캐시가 있으면 받지 않고 캐시를 쓴다. 캐시가 없거나 깨졌으면 받는다. */
    public Result load(BuiltInTable table) {
        try {
            Optional<List<TableEntry>> cached = cache.load(table);
            if (cached.isPresent()) {
                return new Result(table, Status.CACHED, cached.get(), "");
            }
        } catch (IOException | IllegalArgumentException e) {
            // 깨진 캐시는 새로 받아 덮어쓴다
        }
        return sync(table);
    }

    /** 불러온 표와 통합 오버조이로 레벨 색인을 만든다. */
    public static TableIndex index(List<Result> results) {
        Map<BuiltInTable, List<TableEntry>> tables = new EnumMap<>(BuiltInTable.class);
        for (Result result : results) {
            tables.put(result.table(), result.entries());
        }
        tables.put(BuiltInTable.OVERJOY, OverjoyTable.entries());
        return TableIndex.of(tables);
    }

    private static List<Result> forEachTable(Function<BuiltInTable, Result> action) {
        List<Result> results = new ArrayList<>();
        for (BuiltInTable table : BuiltInTable.values()) {
            if (table.page().isPresent()) {
                results.add(action.apply(table));
            }
        }
        return results;
    }

    /** 표 하나를 동기화한다. 페이지 주소가 없는 표면 예외. */
    public Result sync(BuiltInTable table) {
        URI page = table.page().orElseThrow(() -> new IllegalArgumentException("not downloadable: " + table));
        List<TableEntry> entries;
        try {
            entries = downloader.download(page);
        } catch (IOException | IllegalArgumentException e) {
            return fromCache(table, describe(e));
        }
        if (entries.isEmpty()) {
            return fromCache(table, "no entries");
        }
        try {
            cache.save(table, entries);
        } catch (IOException e) {
            // 받은 표는 그대로 쓰고, 저장 실패만 알린다
            return new Result(table, Status.DOWNLOADED, entries, "cache not saved: " + describe(e));
        }
        return new Result(table, Status.DOWNLOADED, entries, "");
    }

    private Result fromCache(BuiltInTable table, String error) {
        try {
            Optional<List<TableEntry>> cached = cache.load(table);
            if (cached.isPresent()) {
                return new Result(table, Status.CACHED, cached.get(), error);
            }
        } catch (IOException | IllegalArgumentException e) {
            return new Result(table, Status.MISSING, List.of(), error + "; cache not readable: " + describe(e));
        }
        return new Result(table, Status.MISSING, List.of(), error);
    }

    private static String describe(Exception e) {
        return e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
    }
}
