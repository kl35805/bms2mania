package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RandomSelectionTest {

    @Test
    void storesFields() {
        RandomSelection selection = new RandomSelection(1270, "#random 6", 1);

        assertEquals(1270, selection.lineNumber());
        assertEquals("#random 6", selection.line());
        assertEquals(1, selection.value());
    }

    @Test
    void messageShowsLineAndChosenValue() {
        assertEquals("1270행: #random 6 → 1", new RandomSelection(1270, "#random 6", 1).message());
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1 })
    void rejectsNonPositiveLineNumber(int lineNumber) {
        assertThrows(IllegalArgumentException.class, () -> new RandomSelection(lineNumber, "#RANDOM 2", 1));
    }

    @Test
    void rejectsNullLine() {
        assertThrows(NullPointerException.class, () -> new RandomSelection(1, null, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1 })
    void rejectsNonPositiveValue(int value) {
        assertThrows(IllegalArgumentException.class, () -> new RandomSelection(1, "#RANDOM 2", value));
    }
}
