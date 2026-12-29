package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TableCacheTest {

    private static final String MD5 = "0123456789abcdef0123456789abcdef";
    private static final String SHA256 = MD5 + MD5;

    @Test
    void savesAndLoadsEntries(@TempDir Path dir) throws IOException {
        TableCache cache = new TableCache(dir.resolve("tables"));
        List<TableEntry> entries = List.of(
                new TableEntry(MD5, SHA256, "12", "薄雲", "a"),
                new TableEntry(MD5, null, "dl BEGINNER", "t", ""),
                new TableEntry(null, SHA256, "保留", "t", "a"));

        cache.save(BuiltInTable.DELAYJOY, entries);

        assertEquals(dir.resolve("tables").resolve("dl.json"), cache.file(BuiltInTable.DELAYJOY));
        assertEquals(Optional.of(entries), cache.load(BuiltInTable.DELAYJOY));
    }

    @Test
    void missingCacheIsEmpty(@TempDir Path dir) throws IOException {
        TableCache cache = new TableCache(dir);

        assertEquals(Optional.empty(), cache.load(BuiltInTable.STELLA));
        assertEquals(Optional.empty(), cache.lastSynced(BuiltInTable.STELLA));
    }

    @Test
    void saveReplacesWithoutLeftovers(@TempDir Path dir) throws IOException {
        TableCache cache = new TableCache(dir);
        List<TableEntry> newer = List.of(new TableEntry(MD5, null, "8", "t", "a"));

        cache.save(BuiltInTable.STELLA, List.of(new TableEntry(MD5, null, "7", "t", "a")));
        cache.save(BuiltInTable.STELLA, newer);

        assertEquals(Optional.of(newer), cache.load(BuiltInTable.STELLA));
        assertTrue(cache.lastSynced(BuiltInTable.STELLA).isPresent());
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(List.of(dir.resolve("st.json")), files.toList());
        }
    }
}
