package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class TableEntryTest {

    private static final String MD5 = "0123456789abcdef0123456789abcdef";
    private static final String SHA256 = MD5 + MD5;

    @Test
    void acceptsEitherHash() {
        assertDoesNotThrow(() -> new TableEntry(MD5, null, "1", "", ""));
        assertDoesNotThrow(() -> new TableEntry(null, SHA256, "1", "", ""));
    }

    @Test
    void rejectsMissingHashes() {
        assertThrows(IllegalArgumentException.class, () -> new TableEntry(null, null, "1", "", ""));
    }

    @Test
    void rejectsMalformedHashes() {
        assertThrows(IllegalArgumentException.class, () -> new TableEntry(MD5.toUpperCase(), null, "1", "", ""));
        assertThrows(IllegalArgumentException.class, () -> new TableEntry(SHA256, null, "1", "", ""));
        assertThrows(IllegalArgumentException.class, () -> new TableEntry(null, MD5, "1", "", ""));
    }

    @Test
    void rejectsBlankLevel() {
        assertThrows(IllegalArgumentException.class, () -> new TableEntry(MD5, null, " ", "", ""));
    }
}
