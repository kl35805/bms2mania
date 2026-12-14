package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.ChartHash;

class TableIndexTest {

    private static final String MD5 = "0123456789abcdef0123456789abcdef";
    private static final String SHA256 = MD5 + MD5;
    private static final String OTHER_MD5 = "f".repeat(32);
    private static final ChartHash CHART = new ChartHash(MD5, SHA256);

    private static TableEntry md5(String level) {
        return new TableEntry(MD5, null, level, "", "");
    }

    @Test
    void findsByMd5OrSha256() {
        TableIndex index = TableIndex.of(Map.of(
                BuiltInTable.STELLA, List.of(md5("7")),
                BuiltInTable.SATELLITE, List.of(new TableEntry(null, SHA256, "3", "", ""))));

        assertEquals(List.of(new TableLevel(BuiltInTable.SATELLITE, "3"), new TableLevel(BuiltInTable.STELLA, "7")),
                index.levels(CHART));
    }

    @Test
    void ordersByTableNotByInput() {
        TableIndex index = TableIndex.of(Map.of(
                BuiltInTable.OVERJOY, List.of(md5("6")),
                BuiltInTable.DELAYJOY, List.of(md5("dl12"))));

        assertEquals(List.of(new TableLevel(BuiltInTable.DELAYJOY, "12"), new TableLevel(BuiltInTable.OVERJOY, "6")),
                index.levels(CHART));
    }

    @Test
    void firstEntryWinsWithinTable() {
        TableIndex index = TableIndex.of(Map.of(BuiltInTable.STELLA, List.of(md5("7"), md5("8"))));

        assertEquals(List.of(new TableLevel(BuiltInTable.STELLA, "7")), index.levels(CHART));
    }

    @Test
    void skipsExcludedLevels() {
        TableIndex index = TableIndex.of(Map.of(BuiltInTable.DELAYJOY, List.of(md5("保留"))));

        assertEquals(List.of(), index.levels(CHART));
    }

    @Test
    void unknownChartHasNoLevels() {
        TableIndex index = TableIndex.of(Map.of(BuiltInTable.STELLA, List.of(md5("7"))));

        assertEquals(List.of(), index.levels(new ChartHash(OTHER_MD5, "e".repeat(64))));
    }
}
