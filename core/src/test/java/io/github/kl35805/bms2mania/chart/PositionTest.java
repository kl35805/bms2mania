package io.github.kl35805.bms2mania.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.kl35805.bms2mania.bms.ChannelEvent;

class PositionTest {

    @Test
    void reducesFraction() {
        Position position = new Position(1, 2, 4);

        assertEquals(1, position.index());
        assertEquals(2, position.size());
    }

    @Test
    void zeroIndexBecomesZeroOverOne() {
        assertEquals(Position.start(3), new Position(3, 0, 16));
    }

    @Test
    void sameFractionsAreEqual() {
        assertEquals(new Position(1, 1, 3), new Position(1, 2, 6));
        assertEquals(0, new Position(1, 1, 3).compareTo(new Position(1, 2, 6)));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 1, 2,  1, 0, 1", // 마디가 다르면 마디 번호로 비교
            "1, 1, 3,  1, 1, 2", // 1/3 < 1/2
            "1, 5, 64, 1, 3, 32" // 5/64 < 6/64
    })
    void ordersPositions(int m1, int i1, int s1, int m2, int i2, int s2) {
        assertTrue(new Position(m1, i1, s1).compareTo(new Position(m2, i2, s2)) < 0);
        assertTrue(new Position(m2, i2, s2).compareTo(new Position(m1, i1, s1)) > 0);
    }

    @Test
    void sortsLikeBigLoveMeasure058() {
        // 같은 박 안에서 레인마다 칸 수가 다른 계단 모양 (0, 4, 8, 12, 15, 18, 21 / 192)
        List<Position> positions = new ArrayList<>(List.of(
                new Position(58, 7, 64), new Position(58, 3, 32), new Position(58, 5, 64),
                new Position(58, 1, 16), new Position(58, 1, 24), new Position(58, 1, 48),
                Position.start(58)));

        positions.sort(null);

        assertEquals(List.of(
                Position.start(58), new Position(58, 1, 48), new Position(58, 1, 24),
                new Position(58, 1, 16), new Position(58, 5, 64), new Position(58, 3, 32),
                new Position(58, 7, 64)), positions);
    }

    @Test
    void createsFromChannelEvent() {
        assertEquals(new Position(2, 3, 16), Position.of(new ChannelEvent(2, "11", 6, 32, 1)));
    }

    @Test
    void fractionIsIndexOverSize() {
        assertEquals(0.1875, new Position(2, 6, 32).fraction());
    }

    @ParameterizedTest
    @CsvSource({ "-1, 0, 1", "1, 0, 0", "1, -1, 4", "1, 4, 4" })
    void rejectsInvalidValues(int measure, int index, int size) {
        assertThrows(IllegalArgumentException.class, () -> new Position(measure, index, size));
    }
}
