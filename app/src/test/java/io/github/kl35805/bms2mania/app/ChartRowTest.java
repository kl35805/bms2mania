package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.library.LibraryEntry;
import io.github.kl35805.bms2mania.library.SearchItem;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableLevel;

class ChartRowTest {

    private static SearchItem item(String title, List<TableLevel> levels) {
        LibraryEntry entry = new LibraryEntry(Path.of("bms", "黒鳶", "insane.bme"), ChartHash.of(new byte[0]), title,
                "うまるつふり", "12", true, List.of());
        return new SearchItem(entry, levels);
    }

    @Test
    void showsChartInformation() {
        ChartRow row = ChartRow.of(item("黒鳶 [INSANE]", List.of(new TableLevel(BuiltInTable.STELLA, "3"),
                new TableLevel(BuiltInTable.DYSTOPIA, "1"))));

        assertEquals("黒鳶 [INSANE]", row.title());
        assertEquals("うまるつふり", row.artist());
        assertEquals("12", row.level());
        assertEquals("st3 · dy1", row.tableLevel());
    }

    @Test
    void emptyTitleShowsFileName() {
        assertEquals("insane.bme", ChartRow.of(item(" ", List.of())).title());
        assertEquals("Unlisted", ChartRow.of(item("", List.of())).tableLevel());
    }

    @Test
    void ordersNumbersByValue() {
        List<String> levels = new ArrayList<>(List.of("st12", "Unlisted", "st9", "st10", "dy2", "st1"));
        levels.sort(ChartRow.ORDER);
        assertEquals(List.of("dy2", "st1", "st9", "st10", "st12", "Unlisted"), levels);

        List<String> plain = new ArrayList<>(List.of("12", "", "9", "010", "99999999999999999999"));
        plain.sort(ChartRow.ORDER);
        assertEquals(List.of("", "9", "010", "12", "99999999999999999999"), plain);
    }

    @Test
    void tableLevelColumnOrdersByLevel() {
        List<ChartRow> rows = new ArrayList<>();
        for (String level : List.of("DELAYMASTER", "12", "-1", "BEGINNER", "2", "-2")) {
            rows.add(ChartRow.of(item(level, List.of(new TableLevel(BuiltInTable.DELAYJOY, level)))));
        }
        rows.add(ChartRow.of(item("unlisted", List.of())));
        rows.add(ChartRow.of(item("stella", List.of(new TableLevel(BuiltInTable.STELLA, "1")))));
        rows.sort(ChartRow.TABLE_LEVEL_ORDER);

        assertEquals(List.of("st1", "dl BEGINNER", "dl-2", "dl-1", "dl2", "dl12", "dl DELAYMASTER", "Unlisted"),
                rows.stream().map(ChartRow::tableLevel).toList());
    }

    @Test
    void tableLevelColumnCanCompareSearchedTableFirst() {
        List<ChartRow> rows = new ArrayList<>(List.of(
                ChartRow.of(item("a", List.of(new TableLevel(BuiltInTable.SATELLITE, "8"),
                        new TableLevel(BuiltInTable.DELAYJOY, "-2")))),
                ChartRow.of(item("b", List.of(new TableLevel(BuiltInTable.SATELLITE, "9"),
                        new TableLevel(BuiltInTable.DELAYJOY, "BEGINNER"))))));

        rows.sort(ChartRow.tableLevelOrder(List.of(BuiltInTable.DELAYJOY)));
        assertEquals(List.of("sl9 · dl BEGINNER", "sl8 · dl-2"), rows.stream().map(ChartRow::tableLevel).toList());

        rows.sort(ChartRow.TABLE_LEVEL_ORDER);
        assertEquals(List.of("sl8 · dl-2", "sl9 · dl BEGINNER"), rows.stream().map(ChartRow::tableLevel).toList());
    }

    @Test
    void ignoresCaseOfLetters() {
        List<String> titles = new ArrayList<>(List.of("beta", "Alpha", "ALPHA 2", "alpha 10"));
        titles.sort(ChartRow.ORDER);
        assertEquals(List.of("Alpha", "ALPHA 2", "alpha 10", "beta"), titles);
    }
}
