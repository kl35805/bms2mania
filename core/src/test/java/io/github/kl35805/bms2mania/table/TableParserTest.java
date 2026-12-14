package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

class TableParserTest {

    private static final String MD5 = "0123456789abcdef0123456789abcdef";
    private static final String SHA256 = MD5 + MD5;

    // ---- header ----

    @Test
    void readsHeaderAndIgnoresOtherKeys() {
        TableParser.Header header = TableParser.parseHeader("""
                {"name": "Stella", "symbol": "st", "data_url": "score.json", "course": [[{"name": "x"}]]}
                """);

        assertEquals(new TableParser.Header("Stella", "score.json"), header);
    }

    @Test
    void headerWithoutDataUrlFails() {
        assertThrows(IllegalArgumentException.class, () -> TableParser.parseHeader("{\"name\": \"x\"}"));
    }

    @Test
    void invalidJsonFails() {
        assertThrows(IllegalArgumentException.class, () -> TableParser.parseHeader("<html>"));
        assertThrows(IllegalArgumentException.class, () -> TableParser.parseData("{\"name\": \"x\"}"));
    }

    // ---- data ----

    @Test
    void readsEntry() {
        List<TableEntry> entries = TableParser.parseData("""
                [{"md5": "%s", "sha256": "%s", "level": "12", "title": "Moon", "artist": "Artist", "url": "x"}]
                """.formatted(MD5, SHA256));

        assertEquals(List.of(new TableEntry(MD5, SHA256, "12", "Moon", "Artist")), entries);
    }

    @Test
    void decidesHashTypeByLength() {
        // md5 칸에 SHA-256을 적은 항목 (Delayjoy)
        List<TableEntry> entries = TableParser.parseData("[{\"md5\": \"%s\", \"level\": \"1\"}]".formatted(SHA256));

        assertEquals(List.of(new TableEntry(null, SHA256, "1", "", "")), entries);
    }

    @Test
    void lowercasesHashes() {
        List<TableEntry> entries = TableParser.parseData(
                "[{\"md5\": \"%s\", \"level\": \"1\"}]".formatted(MD5.toUpperCase()));

        assertEquals(MD5, entries.get(0).md5());
    }

    @Test
    void treatsNumericLevelAsText() {
        List<TableEntry> entries = TableParser.parseData("[{\"md5\": \"%s\", \"level\": 3}]".formatted(MD5));

        assertEquals("3", entries.get(0).level());
    }

    @Test
    void skipsEntriesWithoutHashOrLevel() {
        List<TableEntry> entries = TableParser.parseData("""
                [
                  {"md5": "", "sha256": "null", "level": "1"},
                  {"md5": null, "level": "1"},
                  {"md5": "not-a-hash", "level": "1"},
                  {"md5": "%s"},
                  {"md5": "%s", "level": " "},
                  "text",
                  {"md5": "%s", "level": "？"}
                ]
                """.formatted(MD5, MD5, MD5));

        assertEquals(List.of(new TableEntry(MD5, null, "？", "", "")), entries);
    }
}
