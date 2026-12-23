package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableCache;
import io.github.kl35805.bms2mania.table.TableEntry;

class SyncTimesTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Instant NOW = Instant.parse("2026-12-23T13:05:00Z"); // 서울 12-23 22:05

    /** 받아 오는 네 표 모두 같은 시각. */
    private static Map<BuiltInTable, Optional<Instant>> all(Instant time) {
        Map<BuiltInTable, Optional<Instant>> times = new EnumMap<>(BuiltInTable.class);
        for (BuiltInTable table : List.of(BuiltInTable.SATELLITE, BuiltInTable.STELLA, BuiltInTable.DYSTOPIA,
                BuiltInTable.DELAYJOY)) {
            times.put(table, Optional.of(time));
        }
        return times;
    }

    @Test
    void readsCacheFileTimesWithoutOverjoy(@TempDir Path dir) throws IOException {
        TableCache cache = new TableCache(dir);
        List<TableEntry> entries = List.of(new TableEntry("0".repeat(32), null, "1", "", ""));
        Map<BuiltInTable, Optional<Instant>> expected = all(NOW);
        expected.put(BuiltInTable.DYSTOPIA, Optional.of(NOW.minus(Duration.ofDays(8))));
        for (Map.Entry<BuiltInTable, Optional<Instant>> table : expected.entrySet()) {
            cache.save(table.getKey(), entries);
            Files.setLastModifiedTime(cache.file(table.getKey()), FileTime.from(table.getValue().orElseThrow()));
        }

        SyncTimes times = SyncTimes.read(cache);

        assertEquals(expected, times.times());
        assertEquals(Optional.of(NOW.minus(Duration.ofDays(8))), times.oldest());
        assertTrue(times.needsSync(NOW));
    }

    @Test
    void tableNeverSyncedNeedsSync(@TempDir Path dir) throws IOException {
        new TableCache(dir).save(BuiltInTable.SATELLITE, List.of(new TableEntry("0".repeat(32), null, "1", "", "")));

        SyncTimes times = SyncTimes.read(new TableCache(dir));

        assertEquals(Optional.empty(), times.oldest());
        assertTrue(times.needsSync(NOW));
        assertEquals("마지막: -", times.label(SEOUL));
        assertTrue(times.details(SEOUL).contains("dy: 받은 적 없음"));
    }

    @Test
    void needsSyncOnlyAfterOneDay() {
        assertFalse(new SyncTimes(all(NOW.minus(Duration.ofHours(23)))).needsSync(NOW));
        assertFalse(new SyncTimes(all(NOW.minus(SyncTimes.MAX_AGE))).needsSync(NOW));

        Map<BuiltInTable, Optional<Instant>> oneOld = all(NOW);
        oneOld.put(BuiltInTable.DELAYJOY, Optional.of(NOW.minus(Duration.ofHours(25))));
        assertTrue(new SyncTimes(oneOld).needsSync(NOW));
    }

    @Test
    void showsOldestTimeAndEachTable() {
        Map<BuiltInTable, Optional<Instant>> times = all(NOW);
        times.put(BuiltInTable.STELLA, Optional.of(NOW.minus(Duration.ofHours(1))));
        SyncTimes syncTimes = new SyncTimes(times);

        assertEquals("마지막: 12-23 21:05", syncTimes.label(SEOUL));
        assertEquals("sl: 12-23 22:05\nst: 12-23 21:05\ndy: 12-23 22:05\ndl: 12-23 22:05", syncTimes.details(SEOUL));
    }
}
