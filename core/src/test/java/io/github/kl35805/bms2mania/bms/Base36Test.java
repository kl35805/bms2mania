package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class Base36Test {

    @ParameterizedTest
    @CsvSource({
            "00, 0",
            "01, 1",
            "09, 9",
            "0A, 10",
            "0Z, 35",
            "10, 36",
            "1Z, 71",
            "ZZ, 1295",
    })
    void parsesBase36(String text, int expected) {
        assertEquals(expected, Base36.parse(text));
    }

    @Test
    void parseIsCaseInsensitive() {
        assertEquals(Base36.parse("AZ"), Base36.parse("az"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "1", "123", "0!", "-1", " 1" })
    void rejectsInvalidText(String text) {
        assertThrows(IllegalArgumentException.class, () -> Base36.parse(text));
    }

    @Test
    void formatRoundTripsAllValues() {
        for (int value = 0; value <= Base36.MAX; value++) {
            assertEquals(value, Base36.parse(Base36.format(value)));
        }
    }

    @Test
    void formatsUppercaseWithLeadingZero() {
        assertEquals("0A", Base36.format(10));
        assertEquals("ZZ", Base36.format(1295));
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 1296 })
    void rejectsOutOfRangeValue(int value) {
        assertThrows(IllegalArgumentException.class, () -> Base36.format(value));
    }
}
