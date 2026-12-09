package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RandomStrategyTest {

    @ParameterizedTest
    @ValueSource(ints = { 1, 6, 1295 })
    void firstAlwaysChoosesOne(int max) {
        assertEquals(1, RandomStrategy.FIRST.choose(max));
    }

    @Test
    void customStrategyCanBeWrittenAsLambda() {
        RandomStrategy last = max -> max;

        assertEquals(6, last.choose(6));
    }
}
