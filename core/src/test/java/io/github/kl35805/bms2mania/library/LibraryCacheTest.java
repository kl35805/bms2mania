package io.github.kl35805.bms2mania.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.RandomSelection;

class LibraryCacheTest {

    private static Library library(Path dir) {
        Path root = dir.resolve("[うまるつふり] 黒鳶～こくえん～");
        LibraryEntry seven = new LibraryEntry(root.resolve("薄雲.bme"), ChartHash.of(new byte[] { 1 }),
                "薄雲 [六角形的+]", "薄荷堂 龍", true,
                List.of(new RandomSelection(2009, "#RANDOM 21", 1), new RandomSelection(2157, "#random 7", 1)));
        LibraryEntry five = new LibraryEntry(root.resolve("five.bms"), ChartHash.of(new byte[] { 2 }),
                "", "", false, List.of());
        return new Library(List.of(root, dir.resolve("노래")),
                List.of(new LibraryFile(seven, 95965, 1_780_000_000_123L), new LibraryFile(five, 0, 0)));
    }

    @Test
    void missingCacheIsEmpty(@TempDir Path dir) throws IOException {
        assertEquals(Library.empty(), new LibraryCache(dir.resolve("library.json")).load());
    }

    @Test
    void savesAndLoads(@TempDir Path dir) throws IOException {
        LibraryCache cache = new LibraryCache(dir.resolve("cache/library.json"));
        Library library = library(dir);

        cache.save(library);

        assertEquals(library, cache.load());
    }

    @Test
    void savesUtf8(@TempDir Path dir) throws IOException {
        LibraryCache cache = new LibraryCache(dir.resolve("library.json"));

        cache.save(library(dir));

        String text = new String(Files.readAllBytes(cache.file()), StandardCharsets.UTF_8);
        assertTrue(text.contains("黒鳶～こくえん～"));
        assertTrue(text.contains("薄荷堂 龍"));
    }

    @Test
    void overwritesWithoutLeavingTempFiles(@TempDir Path dir) throws IOException {
        LibraryCache cache = new LibraryCache(dir.resolve("library.json"));

        cache.save(library(dir));
        cache.save(Library.empty());

        assertEquals(Library.empty(), cache.load());
        try (var files = Files.list(dir)) {
            assertEquals(List.of(cache.file()), files.toList());
        }
    }

    @Test
    void readsCacheWithPlayLevel(@TempDir Path dir) throws IOException {
        // v0.1.0 캐시에는 #PLAYLEVEL(playLevel)이 있다. 지금은 쓰지 않으므로 무시하고 읽는다
        LibraryCache cache = new LibraryCache(dir.resolve("library.json"));
        Files.writeString(cache.file(), """
                {"version":1,"roots":[],"files":[{"path":"a.bms","size":1,"modified":2,"md5":"m","sha256":"s",
                "title":"Moon","artist":"A","playLevel":"12","sevenKey":true,"randomSelections":[]}]}""");

        LibraryEntry entry = cache.load().files().getFirst().entry();

        assertEquals("Moon", entry.title());
        assertTrue(entry.sevenKey());
    }

    @Test
    void brokenCacheFails(@TempDir Path dir) throws IOException {
        LibraryCache cache = new LibraryCache(dir.resolve("library.json"));

        for (String text : List.of("not json", "[]", "{\"version\":999,\"roots\":[],\"files\":[]}",
                "{\"version\":1,\"files\":[]}", "{\"version\":1,\"roots\":[],\"files\":[{\"path\":\"a.bms\"}]}")) {
            Files.writeString(cache.file(), text);
            assertThrows(IllegalArgumentException.class, cache::load, text);
        }
    }

    @Test
    void nonUtf8CacheFails(@TempDir Path dir) throws IOException {
        LibraryCache cache = new LibraryCache(dir.resolve("library.json"));
        Files.write(cache.file(), new byte[] { (byte) 0x82, (byte) 0xA0 });

        assertThrows(IllegalArgumentException.class, cache::load);
    }

    @Test
    void defaultLocationIsUserHome() {
        assertEquals(Path.of(System.getProperty("user.home"), ".bms2mania", "library.json"),
                LibraryCache.inUserHome().file());
    }
}
