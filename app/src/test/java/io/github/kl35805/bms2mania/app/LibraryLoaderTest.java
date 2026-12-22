package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.library.Library;
import io.github.kl35805.bms2mania.library.LibraryCache;
import io.github.kl35805.bms2mania.library.LibraryScanner;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableCache;
import io.github.kl35805.bms2mania.table.TableDownloader;
import io.github.kl35805.bms2mania.table.TableEntry;
import io.github.kl35805.bms2mania.table.TableLevel;
import io.github.kl35805.bms2mania.table.TableSync;

class LibraryLoaderTest {

    /** 표는 캐시만 쓴다. 캐시가 없는 표는 받기에 실패한다. */
    private static TableSync offline(Path dir) {
        return new TableSync(new TableDownloader(uri -> {
            throw new IOException("offline");
        }), new TableCache(dir.resolve("tables")));
    }

    @Test
    void loadsSavedLibraryAndTables(@TempDir Path dir) throws IOException {
        Path bms = Files.createDirectories(dir.resolve("bms"));
        Path chart = Files.writeString(bms.resolve("seven.bms"), "#TITLE Seven\n#00118:01");
        LibraryCache cache = new LibraryCache(dir.resolve("library.json"));
        Library saved = LibraryScanner.scan(List.of(bms), Library.empty()).library();
        cache.save(saved);
        ChartHash hash = ChartHash.of(Files.readAllBytes(chart));
        new TableCache(dir.resolve("tables")).save(BuiltInTable.STELLA,
                List.of(new TableEntry(hash.md5(), null, "12", "Seven", "")));

        LibraryLoader.Loaded loaded = LibraryLoader.load(cache, offline(dir));

        assertEquals(saved, loaded.library());
        assertEquals(List.of(new TableLevel(BuiltInTable.STELLA, "12")), loaded.index().levels(hash));
        assertTrue(loaded.messages().get(0).contains("st 캐시 1개"));
    }

    @Test
    void missingCacheStartsEmptyWithHint(@TempDir Path dir) {
        LibraryLoader.Loaded loaded = LibraryLoader.load(new LibraryCache(dir.resolve("library.json")), offline(dir));

        assertEquals(Library.empty(), loaded.library());
        assertEquals("스캔한 결과가 없습니다. 폴더를 등록하고 [다시 스캔]을 누르세요.", loaded.messages().get(0));
    }

    @Test
    void brokenCacheStartsEmpty(@TempDir Path dir) throws IOException {
        LibraryCache cache = new LibraryCache(dir.resolve("library.json"));
        Files.writeString(cache.file(), "broken");

        LibraryLoader.Loaded loaded = LibraryLoader.load(cache, offline(dir));

        assertEquals(Library.empty(), loaded.library());
        assertTrue(loaded.messages().get(0).startsWith("스캔 캐시가 깨져서 빈 목록으로 시작합니다."));
        assertTrue(loaded.messages().get(0).contains(cache.file().toString()));
    }

    @Test
    void unreadableCacheStartsEmpty(@TempDir Path dir) throws IOException {
        // 캐시 파일 자리에 폴더가 있으면 읽지 못한다
        LibraryCache cache = new LibraryCache(Files.createDirectories(dir.resolve("library.json")));

        LibraryLoader.Loaded loaded = LibraryLoader.load(cache, offline(dir));

        assertEquals(Library.empty(), loaded.library());
        assertTrue(loaded.messages().get(0).startsWith("스캔 캐시를 읽지 못해 빈 목록으로 시작합니다."));
    }
}
