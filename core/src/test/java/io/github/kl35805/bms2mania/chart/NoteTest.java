package io.github.kl35805.bms2mania.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NoteTest {

    private static final Position START = new Position(1, 0, 1);
    private static final Position HALF = new Position(1, 1, 2);

    @Test
    void tapKeepsValues() {
        Note.Tap tap = new Note.Tap(3, START, 5);

        assertEquals(3, tap.lane());
        assertEquals(START, tap.position());
        assertEquals(5, tap.wav());
    }

    @Test
    void holdKeepsValues() {
        Note.Hold hold = new Note.Hold(6, START, HALF, 5);

        assertEquals(6, hold.lane());
        assertEquals(START, hold.position());
        assertEquals(HALF, hold.end());
        assertEquals(5, hold.wav());
    }

    @Test
    void switchCoversBothKinds() {
        // sealed라서 default 없이도 컴파일된다
        assertEquals("tap", kind(new Note.Tap(0, START, 1)));
        assertEquals("hold", kind(new Note.Hold(0, START, HALF, 1)));
    }

    private static String kind(Note note) {
        return switch (note) {
            case Note.Tap tap -> "tap";
            case Note.Hold hold -> "hold";
        };
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 7 })
    void rejectsLaneOutOfRange(int lane) {
        assertThrows(IllegalArgumentException.class, () -> new Note.Tap(lane, START, 1));
        assertThrows(IllegalArgumentException.class, () -> new Note.Hold(lane, START, HALF, 1));
    }

    @Test
    void rejectsNonPositiveWav() {
        assertThrows(IllegalArgumentException.class, () -> new Note.Tap(0, START, 0));
        assertThrows(IllegalArgumentException.class, () -> new Note.Hold(0, START, HALF, 0));
    }

    @Test
    void rejectsNullPosition() {
        assertThrows(NullPointerException.class, () -> new Note.Tap(0, null, 1));
        assertThrows(NullPointerException.class, () -> new Note.Hold(0, null, HALF, 1));
        assertThrows(NullPointerException.class, () -> new Note.Hold(0, START, null, 1));
    }

    @Test
    void holdRejectsEndNotAfterStart() {
        assertThrows(IllegalArgumentException.class, () -> new Note.Hold(0, HALF, HALF, 1));
        assertThrows(IllegalArgumentException.class, () -> new Note.Hold(0, HALF, START, 1));
    }
}
