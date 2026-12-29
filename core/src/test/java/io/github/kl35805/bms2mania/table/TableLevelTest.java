package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class TableLevelTest {

    private static TableLevel level(BuiltInTable table, String level) {
        return new TableLevel(table, level);
    }

    @Test
    void numberLevelIsNotSpaced() {
        TableLevel level = new TableLevel(BuiltInTable.DELAYJOY, "12");

        assertEquals("dl12", level.text());
        assertEquals("dl12", level.tag());
        assertEquals("dl-1", new TableLevel(BuiltInTable.DELAYJOY, "-1").text());
    }

    @Test
    void wordLevelIsSpacedLikeTable() {
        TableLevel beginner = new TableLevel(BuiltInTable.DELAYJOY, "BEGINNER");
        TableLevel master = new TableLevel(BuiltInTable.DELAYJOY, "DELAYMASTER");

        assertEquals("dl BEGINNER", beginner.text());
        assertEquals("dl DELAYMASTER", master.text());
        assertEquals("dlBEGINNER", beginner.tag());
        assertEquals("dlDELAYMASTER", master.tag());
    }

    @Test
    void otherSymbolsAreNotSpaced() {
        assertEquals("dy？", new TableLevel(BuiltInTable.DYSTOPIA, "？").text());
        assertEquals("oj鷺", new TableLevel(BuiltInTable.OVERJOY, "鷺").text());
    }

    @Test
    void ordersByTableThenLevel() {
        List<TableLevel> levels = new ArrayList<>(List.of(level(BuiltInTable.DELAYJOY, "DELAYMASTER"),
                level(BuiltInTable.DYSTOPIA, "1"), level(BuiltInTable.DELAYJOY, "BEGINNER"),
                level(BuiltInTable.STELLA, "12"), level(BuiltInTable.DELAYJOY, "-2")));
        levels.sort(TableLevel.ORDER);

        assertEquals(List.of("st12", "dy1", "dl BEGINNER", "dl-2", "dl DELAYMASTER"),
                levels.stream().map(TableLevel::text).toList());
    }

    @Test
    void listOrderComparesFromFirstAndPutsUnlistedLast() {
        List<TableLevel> st6 = List.of(level(BuiltInTable.STELLA, "6"));
        List<TableLevel> st6dy1 = List.of(level(BuiltInTable.STELLA, "6"), level(BuiltInTable.DYSTOPIA, "1"));
        List<TableLevel> st7 = List.of(level(BuiltInTable.STELLA, "7"));
        List<List<TableLevel>> lists = new ArrayList<>(List.of(List.of(), st7, st6dy1, st6));
        lists.sort(TableLevel.LIST_ORDER);

        assertEquals(List.of(st6, st6dy1, st7, List.of()), lists);
    }

    @Test
    void startsWithLetterIsAsciiOnly() {
        assertTrue(TableLevel.startsWithLetter("BEGINNER"));
        assertTrue(TableLevel.startsWithLetter("beginner"));
        assertFalse(TableLevel.startsWithLetter("12"));
        assertFalse(TableLevel.startsWithLetter("-1"));
        assertFalse(TableLevel.startsWithLetter("Ｂ"));
        assertFalse(TableLevel.startsWithLetter(""));
    }
}
