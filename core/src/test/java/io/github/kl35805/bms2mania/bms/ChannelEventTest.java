package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ChannelEventTest {

    @Test
    void storesFields() {
        // #00211:TI0000000000Q5... 의 7번째 칸 (BIG LOVE [HEARTFUL] 마디 002)
        ChannelEvent event = new ChannelEvent(2, "11", 6, 32, Base36.parse("Q5"));

        assertEquals(2, event.measure());
        assertEquals("11", event.channel());
        assertEquals(6, event.index());
        assertEquals(32, event.size());
        assertEquals(941, event.value());
    }

    @Test
    void normalizesChannelToUppercase() {
        assertEquals("1A", new ChannelEvent(1, "1a", 0, 1, 1).channel());
    }

    @Test
    void fractionIsIndexOverSize() {
        assertEquals(0.1875, new ChannelEvent(2, "11", 6, 32, 1).fraction());
    }

    @Test
    void sameRhythmWithDifferentSizeHasSameFraction() {
        // "0102"의 두 번째 칸과 "01000200"의 세 번째 칸은 같은 위치
        ChannelEvent half = new ChannelEvent(1, "11", 1, 2, 2);
        ChannelEvent twoQuarters = new ChannelEvent(1, "11", 2, 4, 2);

        assertEquals(half.fraction(), twoQuarters.fraction());
    }

    @Test
    void equalWhenAllFieldsEqualAfterNormalization() {
        assertEquals(new ChannelEvent(1, "1A", 0, 4, 1), new ChannelEvent(1, "1a", 0, 4, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 1000 })
    void rejectsMeasureOutOfRange(int measure) {
        assertThrows(IllegalArgumentException.class, () -> new ChannelEvent(measure, "11", 0, 1, 1));
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "1", "123", "1!" })
    void rejectsInvalidChannel(String channel) {
        assertThrows(IllegalArgumentException.class, () -> new ChannelEvent(1, channel, 0, 1, 1));
    }

    @Test
    void rejectsNullChannel() {
        assertThrows(NullPointerException.class, () -> new ChannelEvent(1, null, 0, 1, 1));
    }

    @ParameterizedTest
    @CsvSource({ "-1, 4", "4, 4" })
    void rejectsIndexOutOfRange(int index, int size) {
        assertThrows(IllegalArgumentException.class, () -> new ChannelEvent(1, "11", index, size, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -1 })
    void rejectsNonPositiveSize(int size) {
        assertThrows(IllegalArgumentException.class, () -> new ChannelEvent(1, "11", 0, size, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 3844 })
    void rejectsValueOutOfRange(int value) {
        assertThrows(IllegalArgumentException.class, () -> new ChannelEvent(1, "11", 0, 1, value));
    }

    @Test
    void acceptsBase62Value() {
        assertEquals(3843, new ChannelEvent(1, "11", 0, 1, 3843).value());
    }
}
