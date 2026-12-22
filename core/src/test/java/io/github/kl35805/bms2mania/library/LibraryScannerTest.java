package io.github.kl35805.bms2mania.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LibraryScannerTest {

    private static final String SEVEN_KEY = "#00118:01";
    private static final String FIVE_KEY = "#00111:01";

    /** {@code dir/relative}에 채보를 쓴다. 중간 폴더는 만든다. */
    private static Path chart(Path dir, String relative, String title, String channel) throws IOException {
        Path file = dir.resolve(relative);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, "#TITLE " + title + "\n" + channel);
    }

    private static List<Path> paths(LibraryScanner.Result result) {
        return result.library().files().stream().map(LibraryFile::path).toList();
    }

    @Test
    void findsChartsRecursivelyByExtension(@TempDir Path dir) throws IOException {
        Path a = chart(dir, "song/a.bms", "A", SEVEN_KEY);
        Path b = chart(dir, "song/b.BME", "B", SEVEN_KEY);
        Path c = chart(dir, "other/deep/c.bml", "C", FIVE_KEY);
        Files.writeString(dir.resolve("song/readme.txt"), "x");
        Files.writeString(dir.resolve("song/d.pms"), "#00118:01");
        Files.writeString(dir.resolve("song/e.bmson"), "{}");

        LibraryScanner.Result result = LibraryScanner.scan(List.of(dir), Library.empty());

        assertEquals(List.of(c, a, b), paths(result));
        assertEquals(3, result.read());
        assertEquals(0, result.reused());
        assertEquals(List.of(), result.failures());
        assertEquals(List.of(dir.toAbsolutePath().normalize()), result.library().roots());
    }

    @Test
    void readsEntries(@TempDir Path dir) throws IOException {
        chart(dir, "song/a.bms", "Seven", SEVEN_KEY);
        chart(dir, "song/b.bms", "Five", FIVE_KEY);

        Library library = LibraryScanner.scan(List.of(dir), Library.empty()).library();

        assertEquals(List.of("Seven", "Five"), library.entries().stream().map(LibraryEntry::title).toList());
        assertEquals(List.of("Seven"), library.sevenKeyEntries().stream().map(LibraryEntry::title).toList());
    }

    @Test
    void scansSeveralRoots(@TempDir Path dir) throws IOException {
        Path first = Files.createDirectories(dir.resolve("first"));
        Path second = Files.createDirectories(dir.resolve("second"));
        Path a = chart(first, "song/a.bms", "A", SEVEN_KEY);
        Path b = chart(second, "song/b.bms", "B", SEVEN_KEY);

        LibraryScanner.Result result = LibraryScanner.scan(List.of(second, first), Library.empty());

        assertEquals(List.of(a, b), paths(result));
        assertEquals(List.of(second, first), result.library().roots());
    }

    @Test
    void overlappingRootsReadEachFileOnce(@TempDir Path dir) throws IOException {
        chart(dir, "song/a.bms", "A", SEVEN_KEY);
        chart(dir, "b.bms", "B", SEVEN_KEY);

        LibraryScanner.Result result = LibraryScanner.scan(
                List.of(dir, dir.resolve("song"), dir.resolve("song/../song")), Library.empty());

        assertEquals(2, result.library().files().size());
        assertEquals(2, result.read());
        assertEquals(List.of(dir, dir.resolve("song")), result.library().roots());
    }

    @Test
    void keepsJapaneseAndKoreanNames(@TempDir Path dir) throws IOException {
        Path japanese = chart(dir, "[うまるつふり] 黒鳶～こくえん～/[kokuen]meisai.bms", "黒鳶", SEVEN_KEY);
        Path korean = chart(dir, "[작곡가] 노래/어나더.bme", "노래", SEVEN_KEY);

        LibraryScanner.Result result = LibraryScanner.scan(List.of(dir.resolve("[うまるつふり] 黒鳶～こくえん～"),
                dir.resolve("[작곡가] 노래")), Library.empty());

        assertEquals(List.of(japanese, korean), paths(result));
        assertEquals("黒鳶", result.library().files().get(0).entry().title());
    }

    @Test
    void reusesUnchangedFiles(@TempDir Path dir) throws IOException {
        chart(dir, "song/a.bms", "A", SEVEN_KEY);
        chart(dir, "song/b.bms", "B", SEVEN_KEY);
        Library first = LibraryScanner.scan(List.of(dir), Library.empty()).library();

        LibraryScanner.Result second = LibraryScanner.scan(List.of(dir), first, LibraryScanner.Progress.NONE,
                LibraryScanner.MissingRoots.FAIL, path -> {
                    throw new AssertionError("must not read " + path);
                });

        assertEquals(0, second.read());
        assertEquals(2, second.reused());
        assertEquals(first, second.library());
        assertSame(first.files().get(0), second.library().files().get(0));
    }

    @Test
    void rereadsFilesWithDifferentSizeOrTime(@TempDir Path dir) throws IOException {
        Path a = chart(dir, "song/a.bms", "A", SEVEN_KEY);
        Path b = chart(dir, "song/b.bms", "B", SEVEN_KEY);
        Library first = LibraryScanner.scan(List.of(dir), Library.empty()).library();

        chart(dir, "song/a.bms", "A changed", SEVEN_KEY); // 크기가 바뀜
        Files.setLastModifiedTime(b, FileTime.fromMillis(Files.getLastModifiedTime(b).toMillis() + 2000));
        LibraryScanner.Result second = LibraryScanner.scan(List.of(dir), first);

        assertEquals(2, second.read());
        assertEquals(0, second.reused());
        assertEquals("A changed", second.library().files().stream()
                .filter(file -> file.path().equals(a)).findFirst().orElseThrow().entry().title());
    }

    @Test
    void dropsDeletedFiles(@TempDir Path dir) throws IOException {
        Path a = chart(dir, "song/a.bms", "A", SEVEN_KEY);
        Path b = chart(dir, "song/b.bms", "B", SEVEN_KEY);
        Library first = LibraryScanner.scan(List.of(dir), Library.empty()).library();

        Files.delete(a);
        LibraryScanner.Result second = LibraryScanner.scan(List.of(dir), first);

        assertEquals(List.of(b), paths(second));
        assertEquals(1, second.removed());
        assertEquals(1, second.reused());
    }

    @Test
    void dropsFilesOfUnregisteredRoots(@TempDir Path dir) throws IOException {
        Path first = Files.createDirectories(dir.resolve("first"));
        Path second = Files.createDirectories(dir.resolve("second"));
        Path a = chart(first, "song/a.bms", "A", SEVEN_KEY);
        chart(second, "song/b.bms", "B", SEVEN_KEY);
        chart(second, "song/c.bms", "C", SEVEN_KEY);
        Library both = LibraryScanner.scan(List.of(first, second), Library.empty()).library();

        LibraryScanner.Result result = LibraryScanner.scan(List.of(first), both);

        assertEquals(List.of(a), paths(result));
        assertEquals(List.of(first), result.library().roots());
        assertEquals(2, result.removed());
    }

    @Test
    void skipsUnreadableFilesAndReportsThem(@TempDir Path dir) throws IOException {
        Path a = chart(dir, "song/a.bms", "A", SEVEN_KEY);
        Path b = chart(dir, "song/b.bms", "B", SEVEN_KEY);

        LibraryScanner.Result result = LibraryScanner.scan(List.of(dir), Library.empty(),
                LibraryScanner.Progress.NONE, LibraryScanner.MissingRoots.FAIL, path -> {
                    if (path.equals(a)) {
                        throw new IOException("locked");
                    }
                    return LibraryEntry.read(path);
                });

        assertEquals(List.of(b), paths(result));
        assertEquals(1, result.read());
        assertEquals(1, result.failures().size());
        assertEquals(a, result.failures().get(0).path());
        assertTrue(result.failures().get(0).message().contains("locked"));
    }

    @Test
    void reportsProgressForEveryFile(@TempDir Path dir) throws IOException {
        chart(dir, "song/a.bms", "A", SEVEN_KEY);
        chart(dir, "song/b.bms", "B", SEVEN_KEY);
        chart(dir, "song/c.bms", "C", SEVEN_KEY);
        List<String> updates = new ArrayList<>();

        LibraryScanner.scan(List.of(dir), Library.empty(), (done, total) -> updates.add(done + "/" + total));

        assertEquals(List.of("1/3", "2/3", "3/3"), updates);
    }

    @Test
    void missingRootFails(@TempDir Path dir) {
        Path missing = dir.resolve("없는 폴더");

        NoSuchFileException e = assertThrows(NoSuchFileException.class,
                () -> LibraryScanner.scan(List.of(missing), Library.empty()));
        assertEquals(missing.toString(), e.getFile());
    }

    @Test
    void fileRootFails(@TempDir Path dir) throws IOException {
        Path file = chart(dir, "a.bms", "A", SEVEN_KEY);

        assertThrows(NotDirectoryException.class, () -> LibraryScanner.scan(List.of(file), Library.empty()));
    }

    @Test
    void missingRootCanBeSkippedKeepingPreviousFiles(@TempDir Path dir) throws IOException {
        Path first = Files.createDirectories(dir.resolve("first"));
        Path second = Files.createDirectories(dir.resolve("second"));
        Path a = chart(first, "song/a.bms", "A", SEVEN_KEY);
        Path b = chart(second, "song/b.bms", "B", SEVEN_KEY);
        Path c = chart(second, "song/c.bms", "C", SEVEN_KEY);
        Library both = LibraryScanner.scan(List.of(first, second), Library.empty()).library();

        Files.move(second, dir.resolve("unplugged")); // 외장 드라이브를 뺀 것처럼
        Path d = chart(first, "song/d.bms", "D", SEVEN_KEY);
        LibraryScanner.Result result = LibraryScanner.scan(List.of(first, second), both,
                LibraryScanner.Progress.NONE, LibraryScanner.MissingRoots.KEEP);

        assertEquals(List.of(a, d, b, c), paths(result));
        assertEquals(List.of(first, second), result.library().roots());
        assertEquals(List.of(second), result.missing());
        assertEquals(1, result.read());
        assertEquals(1, result.reused());
        assertEquals(2, result.kept());
        assertEquals(0, result.removed());
    }

    @Test
    void filesUnderExistingRootAreNotKept(@TempDir Path dir) throws IOException {
        Path child = dir.resolve("child");
        Path a = chart(child, "a.bms", "A", SEVEN_KEY);
        Library first = LibraryScanner.scan(List.of(dir, child), Library.empty()).library();

        Files.move(child, dir.resolve("renamed"));
        LibraryScanner.Result result = LibraryScanner.scan(List.of(dir, child), first,
                LibraryScanner.Progress.NONE, LibraryScanner.MissingRoots.KEEP);

        // 옛 경로는 있는 등록 폴더(dir) 아래에서 방금 확인했으므로 지워진 것이다
        assertEquals(List.of(dir.resolve("renamed/a.bms")), paths(result));
        assertEquals(List.of(child), result.missing());
        assertEquals(0, result.kept());
        assertEquals(1, result.removed());
        assertTrue(result.library().files().stream().noneMatch(file -> file.path().equals(a)));
    }

    @Test
    void missingRootWithoutPreviousFilesMakesEmptyResult(@TempDir Path dir) throws IOException {
        Path missing = dir.resolve("없는 폴더");

        LibraryScanner.Result result = LibraryScanner.scan(List.of(missing), Library.empty(),
                LibraryScanner.Progress.NONE, LibraryScanner.MissingRoots.KEEP);

        assertEquals(List.of(), result.library().files());
        assertEquals(List.of(missing), result.library().roots());
        assertEquals(List.of(missing), result.missing());
    }

    @Test
    void noRootsMakeEmptyLibrary(@TempDir Path dir) throws IOException {
        chart(dir, "song/a.bms", "A", SEVEN_KEY);
        Library first = LibraryScanner.scan(List.of(dir), Library.empty()).library();

        LibraryScanner.Result result = LibraryScanner.scan(List.of(), first);

        assertEquals(Library.empty(), result.library());
        assertEquals(1, result.removed());
    }
}
