package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class BuiltInTableTest {

    @Test
    void symbolsInVersionOrder() {
        assertEquals(List.of("sl", "st", "dy", "dl", "oj"),
                Arrays.stream(BuiltInTable.values()).map(BuiltInTable::symbol).toList());
    }

    @Test
    void onlyOverjoyHasNoPage() {
        assertEquals(List.of(BuiltInTable.OVERJOY),
                Arrays.stream(BuiltInTable.values()).filter(table -> table.page().isEmpty()).toList());
    }

    @Test
    void levelRemovesWhitespace() {
        assertEquals(Optional.of("12"), BuiltInTable.STELLA.level("12"));
        assertEquals(Optional.of("鷺"), BuiltInTable.OVERJOY.level("鷺"));
        assertEquals(Optional.of("AB"), BuiltInTable.DYSTOPIA.level(" A B "));
    }

    @Test
    void delayjoyRemovesOwnSymbol() {
        assertEquals(Optional.of("12"), BuiltInTable.DELAYJOY.level("dl12"));
        assertEquals(Optional.of("-1"), BuiltInTable.DELAYJOY.level("dl-1"));
        assertEquals(Optional.of("BEGINNER"), BuiltInTable.DELAYJOY.level("dl BEGINNER"));
    }

    @Test
    void delayjoyExcludesSubAndUndecided() {
        for (String level : List.of("subdl3", "sub dl0", "subdl BEGINNER", "保留", "査定中")) {
            assertEquals(Optional.empty(), BuiltInTable.DELAYJOY.level(level), level);
        }
    }
}
