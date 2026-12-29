package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ParseWarningTest {

    @Test
    void storesFields() {
        ParseWarning warning = new ParseWarning(12, "#00111:010", "데이터 길이가 홀수");

        assertEquals(12, warning.lineNumber());
        assertEquals("#00111:010", warning.line());
        assertEquals("데이터 길이가 홀수", warning.reason());
    }

    @Test
    void messageContainsLineNumberReasonAndLine() {
        ParseWarning warning = new ParseWarning(12, "#00111:010", "데이터 길이가 홀수");

        assertEquals("12행: 데이터 길이가 홀수 (#00111:010)", warning.message());
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1 })
    void rejectsNonPositiveLineNumber(int lineNumber) {
        assertThrows(IllegalArgumentException.class,
                () -> new ParseWarning(lineNumber, "#00111:01", "이유"));
    }

    @Test
    void rejectsNullLine() {
        assertThrows(NullPointerException.class, () -> new ParseWarning(1, null, "이유"));
    }

    @Test
    void rejectsNullReason() {
        assertThrows(NullPointerException.class, () -> new ParseWarning(1, "#00111:01", null));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", " ", "\t" })
    void rejectsBlankReason(String reason) {
        assertThrows(IllegalArgumentException.class,
                () -> new ParseWarning(1, "#00111:01", reason));
    }
}
