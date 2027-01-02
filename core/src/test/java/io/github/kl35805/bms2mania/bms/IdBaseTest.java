package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IdBaseTest {

    @Test
    void choosesBase62OnlyFor62() {
        assertEquals(IdBase.BASE62, IdBase.of("62"));
        assertEquals(IdBase.BASE62, IdBase.of(" 62 "));
        assertEquals(IdBase.BASE36, IdBase.of("36"));
        assertEquals(IdBase.BASE36, IdBase.of("16"));
        assertEquals(IdBase.BASE36, IdBase.of(""));
        assertEquals(IdBase.BASE36, IdBase.of(null));
    }

    @Test
    void base36IgnoresCase() {
        assertEquals(10, IdBase.BASE36.parse("0A"));
        assertEquals(10, IdBase.BASE36.parse("0a"));
        assertEquals(1295, IdBase.BASE36.parse("zz"));
        assertEquals("0A", IdBase.BASE36.format(10));
    }

    @Test
    void base62DistinguishesCase() {
        assertEquals(10, IdBase.BASE62.parse("0A"));
        assertEquals(36, IdBase.BASE62.parse("0a"));
        assertEquals(62, IdBase.BASE62.parse("10"));
        assertEquals(3843, IdBase.BASE62.parse("zz"));
        assertEquals("0a", IdBase.BASE62.format(36));
        assertEquals("zz", IdBase.BASE62.format(3843));
    }

    @Test
    void maxValues() {
        assertEquals(1295, IdBase.BASE36.max());
        assertEquals(3843, IdBase.BASE62.max());
    }

    @Test
    void base62RoundTripsEveryValue() {
        for (int value = 0; value <= IdBase.BASE62.max(); value++) {
            assertEquals(value, IdBase.BASE62.parse(IdBase.BASE62.format(value)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "0", "000", "0!", "-1", "0_" })
    void base62RejectsInvalidText(String text) {
        assertThrows(IllegalArgumentException.class, () -> IdBase.BASE62.parse(text));
    }

    @Test
    void base62RejectsOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> IdBase.BASE62.format(-1));
        assertThrows(IllegalArgumentException.class, () -> IdBase.BASE62.format(3844));
    }
}
