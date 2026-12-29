package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.bms.ChartHash;

class TableSyncTest {

    private static final String MD5 = "0123456789abcdef0123456789abcdef";
    private static final List<TableEntry> OLD = List.of(new TableEntry(MD5, null, "7", "t", "a"));
    private static final List<TableEntry> NEW = List.of(new TableEntry(MD5, null, "8", "t", "a"));
    private static final String NEW_DATA = "[{\"md5\":\"" + MD5
            + "\",\"level\":\"8\",\"title\":\"t\",\"artist\":\"a\"}]";

    /** 페이지 주소에서 header를 바로 돌려주고, data는 페이지 옆의 data.json. */
    private final Map<URI, String> bodies = new HashMap<>();

    private TableSync sync(Path dir) {
        TableDownloader downloader = new TableDownloader(uri -> {
            String body = bodies.get(uri);
            if (body == null) {
                throw new IOException("not found: " + uri);
            }
            return new TableFetcher.Response(uri, body);
        });
        return new TableSync(downloader, new TableCache(dir));
    }

    private void serve(BuiltInTable table, String data) {
        URI page = table.page().orElseThrow();
        bodies.put(page, "{\"data_url\":\"data.json\"}");
        bodies.put(page.resolve("data.json"), data);
    }

    @Test
    void downloadsAndSaves(@TempDir Path dir) throws IOException {
        serve(BuiltInTable.STELLA, NEW_DATA);

        TableSync.Result result = sync(dir).sync(BuiltInTable.STELLA);

        assertEquals(new TableSync.Result(BuiltInTable.STELLA, TableSync.Status.DOWNLOADED, NEW, ""), result);
        assertEquals(Optional.of(NEW), new TableCache(dir).load(BuiltInTable.STELLA));
    }

    @Test
    void failureUsesCache(@TempDir Path dir) throws IOException {
        new TableCache(dir).save(BuiltInTable.STELLA, OLD);

        TableSync.Result result = sync(dir).sync(BuiltInTable.STELLA);

        assertEquals(TableSync.Status.CACHED, result.status());
        assertEquals(OLD, result.entries());
        assertEquals("not found: https://stellabms.xyz/st/table.html", result.error());
    }

    @Test
    void emptyTableKeepsCache(@TempDir Path dir) throws IOException {
        new TableCache(dir).save(BuiltInTable.STELLA, OLD);
        serve(BuiltInTable.STELLA, "[]");

        TableSync.Result result = sync(dir).sync(BuiltInTable.STELLA);

        assertEquals(new TableSync.Result(BuiltInTable.STELLA, TableSync.Status.CACHED, OLD, "no entries"), result);
        assertEquals(Optional.of(OLD), new TableCache(dir).load(BuiltInTable.STELLA));
    }

    @Test
    void invalidTableKeepsCache(@TempDir Path dir) throws IOException {
        new TableCache(dir).save(BuiltInTable.STELLA, OLD);
        serve(BuiltInTable.STELLA, "{not json");

        assertEquals(TableSync.Status.CACHED, sync(dir).sync(BuiltInTable.STELLA).status());
    }

    @Test
    void missingWithoutCache(@TempDir Path dir) {
        TableSync.Result result = sync(dir).sync(BuiltInTable.DYSTOPIA);

        assertEquals(TableSync.Status.MISSING, result.status());
        assertEquals(List.of(), result.entries());
    }

    @Test
    void syncAllSkipsOverjoy(@TempDir Path dir) {
        List<BuiltInTable> tables = sync(dir).syncAll().stream().map(TableSync.Result::table).toList();

        assertEquals(List.of(BuiltInTable.SATELLITE, BuiltInTable.STELLA, BuiltInTable.DYSTOPIA, BuiltInTable.DELAYJOY),
                tables);
    }

    @Test
    void overjoyIsNotDownloadable(@TempDir Path dir) {
        assertThrows(IllegalArgumentException.class, () -> sync(dir).sync(BuiltInTable.OVERJOY));
    }

    // ---- 캐시 먼저 불러오기 ----

    @Test
    void loadUsesCacheWithoutDownloading(@TempDir Path dir) throws IOException {
        new TableCache(dir).save(BuiltInTable.STELLA, OLD);
        serve(BuiltInTable.STELLA, NEW_DATA);

        assertEquals(new TableSync.Result(BuiltInTable.STELLA, TableSync.Status.CACHED, OLD, ""),
                sync(dir).load(BuiltInTable.STELLA));
    }

    @Test
    void loadDownloadsMissingTable(@TempDir Path dir) throws IOException {
        serve(BuiltInTable.STELLA, NEW_DATA);

        assertEquals(TableSync.Status.DOWNLOADED, sync(dir).load(BuiltInTable.STELLA).status());
        assertEquals(Optional.of(NEW), new TableCache(dir).load(BuiltInTable.STELLA));
    }

    @Test
    void loadReplacesBrokenCache(@TempDir Path dir) throws IOException {
        Files.writeString(new TableCache(dir).file(BuiltInTable.STELLA), "{broken");
        serve(BuiltInTable.STELLA, NEW_DATA);

        assertEquals(new TableSync.Result(BuiltInTable.STELLA, TableSync.Status.DOWNLOADED, NEW, ""),
                sync(dir).load(BuiltInTable.STELLA));
    }

    @Test
    void loadAllSkipsOverjoy(@TempDir Path dir) {
        List<BuiltInTable> tables = sync(dir).loadAll().stream().map(TableSync.Result::table).toList();

        assertEquals(List.of(BuiltInTable.SATELLITE, BuiltInTable.STELLA, BuiltInTable.DYSTOPIA, BuiltInTable.DELAYJOY),
                tables);
    }

    // ---- 색인 ----

    @Test
    void indexIncludesResultsAndOverjoy() {
        TableIndex index = TableSync.index(
                List.of(new TableSync.Result(BuiltInTable.STELLA, TableSync.Status.CACHED, NEW, "")));

        assertEquals(List.of(new TableLevel(BuiltInTable.STELLA, "8")),
                index.levels(new ChartHash(MD5, "0".repeat(64))));
        // The lost (KILLED): 통합 오버조이 7
        assertEquals(List.of(new TableLevel(BuiltInTable.OVERJOY, "7")),
                index.levels(new ChartHash("fc01400d9bd6201eda5156034a68600e", "0".repeat(64))));
    }
}
