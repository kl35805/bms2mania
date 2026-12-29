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
    void listOrderComparesChosenTableFirst() {
        List<TableLevel> sl8dl = List.of(level(BuiltInTable.SATELLITE, "8"), level(BuiltInTable.DELAYJOY, "-2"));
        List<TableLevel> sl9dl = List.of(level(BuiltInTable.SATELLITE, "9"), level(BuiltInTable.DELAYJOY, "BEGINNER"));
        List<TableLevel> dl = List.of(level(BuiltInTable.DELAYJOY, "-2"));
        List<TableLevel> sl7 = List.of(level(BuiltInTable.SATELLITE, "7"));
        List<List<TableLevel>> lists = new ArrayList<>(List.of(sl7, dl, sl8dl, sl9dl));

        lists.sort(TableLevel.listOrder(List.of(BuiltInTable.DELAYJOY)));
        // dl 레벨 순서, dl이 같으면 원래 순서(sl → … → dl), dl이 없으면 뒤
        assertEquals(List.of(sl9dl, sl8dl, dl, sl7), lists);

        lists.sort(TableLevel.listOrder(List.of()));
        assertEquals(List.of(sl7, sl8dl, sl9dl, dl), lists);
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
