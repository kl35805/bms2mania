package io.github.kl35805.bms2mania.osu;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OszWriterTest {

    /** zip 안의 파일 이름과 내용을 들어 있는 순서대로 읽는다. */
    private static Map<String, byte[]> read(Path osz) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (InputStream in = Files.newInputStream(osz);
                ZipInputStream zip = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), zip.readAllBytes());
            }
        }
        return files;
    }

    // ---- 쓰기 ----

    @Test
    void writesEntriesInOrder(@TempDir Path dir) throws IOException {
        Path osz = dir.resolve("test.osz");

        OszWriter.write(osz, List.of(
                OszWriter.Entry.text("chart.osu", "osu file format v14"),
                new OszWriter.Entry("audio.mp3", new byte[] { 1, 2, 3 })));

        Map<String, byte[]> files = read(osz);
        assertEquals(List.of("chart.osu", "audio.mp3"), new ArrayList<>(files.keySet()));
        assertEquals("osu file format v14", new String(files.get("chart.osu"), StandardCharsets.UTF_8));
        assertArrayEquals(new byte[] { 1, 2, 3 }, files.get("audio.mp3"));
    }

    @Test
    void keepsUnicodeNamesAndText(@TempDir Path dir) throws IOException {
        Path osz = dir.resolve("薄荷堂 龍 - 薄雲.osz");
        String name = "薄荷堂 龍 - 薄雲 [六角形的+] (bms2mania) [Unlisted].osu";

        OszWriter.write(osz, List.of(OszWriter.Entry.text(name, "Title:薄雲")));

        assertEquals("Title:薄雲", new String(read(osz).get(name), StandardCharsets.UTF_8));
    }

    @Test
    void marksNamesAsUtf8(@TempDir Path dir) throws IOException {
        Path osz = dir.resolve("test.osz");

        OszWriter.write(osz, List.of(OszWriter.Entry.text("薄雲.osu", "")));

        byte[] bytes = Files.readAllBytes(osz);
        int flags = (bytes[6] & 0xFF) | (bytes[7] & 0xFF) << 8; // 첫 로컬 헤더의 일반 플래그
        assertEquals(0x0800, flags & 0x0800);
    }

    @Test
    void overwritesExistingFile(@TempDir Path dir) throws IOException {
        Path osz = dir.resolve("test.osz");
        Files.writeString(osz, "old");

        OszWriter.write(osz, List.of(OszWriter.Entry.text("new.osu", "new")));

        assertEquals(List.of("new.osu"), new ArrayList<>(read(osz).keySet()));
    }

    @Test
    void leavesNoTempFile(@TempDir Path dir) throws IOException {
        OszWriter.write(dir.resolve("test.osz"), List.of(OszWriter.Entry.text("a.osu", "")));

        try (var files = Files.list(dir)) {
            assertEquals(List.of(dir.resolve("test.osz")), files.toList());
        }
    }

    // ---- 잘못된 입력 ----

    @Test
    void rejectsDuplicateNamesWithoutWriting(@TempDir Path dir) {
        Path osz = dir.resolve("test.osz");

        assertThrows(IllegalArgumentException.class, () -> OszWriter.write(osz, List.of(
                OszWriter.Entry.text("a.osu", ""), OszWriter.Entry.text("A.OSU", ""))));
        assertFalse(Files.exists(osz));
    }

    @Test
    void rejectsInvalidEntryNames() {
        for (String name : List.of("", " ", "dir/a.osu", "dir\\a.osu")) {
            assertThrows(IllegalArgumentException.class, () -> OszWriter.Entry.text(name, ""), name);
        }
    }

    @Test
    void entryCopiesContent() {
        byte[] content = { 1, 2, 3 };

        OszWriter.Entry entry = new OszWriter.Entry("a.bin", content);
        content[0] = 9;

        assertEquals(1, entry.content()[0]);
    }
}
