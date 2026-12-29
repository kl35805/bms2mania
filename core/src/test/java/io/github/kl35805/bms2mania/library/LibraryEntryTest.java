package io.github.kl35805.bms2mania.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.bms.BmsFile;
import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.RandomSelection;

class LibraryEntryTest {

    private static final Path PATH = Path.of("song", "chart.bms");

    private static LibraryEntry entry(String... lines) {
        return LibraryEntry.of(PATH, BmsFile.of(String.join("\n", lines).getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void readsHeadersAndKeyMode() {
        LibraryEntry entry = entry("#TITLE Moon", "#SUBTITLE [ANOTHER]", "#ARTIST  A ", "#PLAYLEVEL 12",
                "#00111:01", "#00118:01");

        assertEquals(PATH, entry.path());
        assertEquals("Moon [ANOTHER]", entry.title());
        assertEquals("A", entry.artist());
        assertEquals("12", entry.playLevel());
        assertTrue(entry.sevenKey());
        assertEquals(List.of(), entry.randomSelections());
    }

    @Test
    void keepsNonSevenKeyCharts() {
        LibraryEntry entry = entry("#TITLE Five", "#00111:01", "#00116:01");

        assertFalse(entry.sevenKey());
        assertEquals("Five", entry.title());
    }

    @Test
    void missingHeadersAreEmpty() {
        LibraryEntry entry = entry("#00118:01");

        assertEquals("", entry.title());
        assertEquals("", entry.artist());
        assertEquals("", entry.playLevel());
    }

    @Test
    void keepsNonNumericPlayLevel() {
        assertEquals("★12", entry("#PLAYLEVEL ★12").playLevel());
    }

    @Test
    void hashComesFromOriginalBytes() {
        byte[] bytes = "#TITLE Moon\n#00118:01".getBytes(StandardCharsets.UTF_8);

        assertEquals(ChartHash.of(bytes), LibraryEntry.of(PATH, BmsFile.of(bytes)).hash());
    }

    @Test
    void recordsRandomSelections() {
        LibraryEntry entry = entry("#RANDOM 2", "#IF 1", "#00118:01", "#ENDIF");

        assertEquals(List.of(new RandomSelection(1, "#RANDOM 2", 1)), entry.randomSelections());
    }

    @Test
    void readsFileWithDetectedEncoding(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("chart.bme");
        byte[] bytes = String.join("\n", "#TITLE 薄雲", "#ARTIST 薄荷堂 龍", "#00118:01")
                .getBytes(Charset.forName("windows-31j"));
        Files.write(file, bytes);

        LibraryEntry entry = LibraryEntry.read(file);

        assertEquals(file, entry.path());
        assertEquals("薄雲", entry.title());
        assertEquals("薄荷堂 龍", entry.artist());
        assertEquals(ChartHash.of(bytes), entry.hash());
    }

    @Test
    void randomSelectionsAreCopied() {
        List<RandomSelection> selections = new ArrayList<>();
        LibraryEntry entry = new LibraryEntry(PATH, ChartHash.of(new byte[0]), "", "", "", true, selections);
        selections.add(new RandomSelection(1, "#RANDOM 2", 1));

        assertEquals(List.of(), entry.randomSelections());
        assertThrows(UnsupportedOperationException.class,
                () -> entry.randomSelections().add(new RandomSelection(1, "#RANDOM 2", 1)));
    }

    @Test
    void rejectsNull() {
        ChartHash hash = ChartHash.of(new byte[0]);

        assertThrows(NullPointerException.class, () -> new LibraryEntry(null, hash, "", "", "", true, List.of()));
        assertThrows(NullPointerException.class, () -> new LibraryEntry(PATH, null, "", "", "", true, List.of()));
        assertThrows(NullPointerException.class, () -> new LibraryEntry(PATH, hash, null, "", "", true, List.of()));
        assertThrows(NullPointerException.class, () -> new LibraryEntry(PATH, hash, "", null, "", true, List.of()));
        assertThrows(NullPointerException.class, () -> new LibraryEntry(PATH, hash, "", "", null, true, List.of()));
        assertThrows(NullPointerException.class, () -> new LibraryEntry(PATH, hash, "", "", "", true, null));
    }
}
