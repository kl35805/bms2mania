package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.ChartHash;

class OverjoyTableTest {

    private static final List<TableEntry> ENTRIES = OverjoyTable.entries();
    private static final TableIndex INDEX = TableIndex.of(Map.of(BuiltInTable.OVERJOY, ENTRIES));

    private static String version(String md5) {
        return LevelFormatter.version(INDEX.levels(new ChartHash(md5, "0".repeat(64))));
    }

    @Test
    void readsAllEntries() {
        assertEquals(434, ENTRIES.size());
        assertTrue(ENTRIES.stream().allMatch(entry -> entry.md5() != null && entry.sha256() == null));
    }

    @Test
    void keepsChartOnlyInOldVersion() {
        // The lost (KILLED): 구 오버조이에만 있음
        assertEquals("oj7", version("fc01400d9bd6201eda5156034a68600e"));
    }

    @Test
    void usesLatestLevel() {
        // ひつぎとふたご [7KEY/PHANTASM]: 구 오버조이 6 → 오버조이 7
        assertEquals("oj7", version("09ed1d6bd689dee2b8ffea8e63aab5f1"));
    }

    @Test
    void keepsNonNumericLevel() {
        // ★LittlE HearTs★
        assertEquals("oj鷺", version("366c24a092f40f28152ca083fefddc5a"));
    }
}
