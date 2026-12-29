package io.github.kl35805.bms2mania.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChartWarningTest {

    @Test
    void messageShowsMeasureFractionAndReason() {
        ChartWarning warning = new ChartWarning(new Position(52, 8, 16), "정의되지 않은 STOP FD");

        assertEquals("마디 052 (1/2): 정의되지 않은 STOP FD", warning.message());
    }

    @Test
    void rejectsNullPosition() {
        assertThrows(NullPointerException.class, () -> new ChartWarning(null, "이유"));
    }

    @Test
    void rejectsNullReason() {
        assertThrows(NullPointerException.class, () -> new ChartWarning(Position.start(1), null));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", " " })
    void rejectsBlankReason(String reason) {
        assertThrows(IllegalArgumentException.class, () -> new ChartWarning(Position.start(1), reason));
    }
}
