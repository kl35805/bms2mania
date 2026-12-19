package io.github.kl35805.bms2mania.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.ChartHash;

class LibraryTest {

    private static LibraryFile file(String name, boolean sevenKey) {
        return new LibraryFile(new LibraryEntry(Path.of(name), ChartHash.of(name.getBytes()), name, "", "",
                sevenKey, List.of()), 10, 20);
    }

    @Test
    void listsSevenKeyEntries() {
        Library library = new Library(List.of(Path.of("bms")), List.of(file("a", true), file("b", false)));

        assertEquals(List.of("a", "b"), library.entries().stream().map(LibraryEntry::title).toList());
        assertEquals(List.of("a"), library.sevenKeyEntries().stream().map(LibraryEntry::title).toList());
    }

    @Test
    void copiesLists() {
        List<Path> roots = new ArrayList<>(List.of(Path.of("bms")));
        List<LibraryFile> files = new ArrayList<>(List.of(file("a", true)));
        Library library = new Library(roots, files);
        roots.clear();
        files.clear();

        assertEquals(1, library.roots().size());
        assertEquals(1, library.files().size());
        assertThrows(UnsupportedOperationException.class, () -> library.files().clear());
    }

    @Test
    void fileComparesSizeAndTime() {
        LibraryFile file = file("a", true);

        assertEquals(Path.of("a"), file.path());
        assertTrue(file.unchanged(10, 20));
        assertFalse(file.unchanged(11, 20));
        assertFalse(file.unchanged(10, 21));
        assertThrows(NullPointerException.class, () -> new LibraryFile(null, 0, 0));
    }
}
