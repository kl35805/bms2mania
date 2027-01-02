package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.library.LibraryCache;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableCache;
import io.github.kl35805.bms2mania.table.TableDownloader;
import io.github.kl35805.bms2mania.table.TableEntry;
import io.github.kl35805.bms2mania.table.TableFetcher;
import io.github.kl35805.bms2mania.table.TableSync;

class CommandLineTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    /** 가짜 사이트: 주소별 본문. 등록하지 않은 주소는 받기에 실패한다. */
    private final Map<URI, String> bodies = new HashMap<>();

    /** 캐시는 {@code dir/tables}·{@code dir/library.json}에 두고, 표는 가짜 사이트에서 받는다. */
    private int run(Path dir, String... args) {
        TableDownloader downloader = new TableDownloader(uri -> {
            String body = bodies.get(uri);
            if (body == null) {
                throw new IOException("offline");
            }
            return new TableFetcher.Response(uri, body);
        });
        return CommandLine.run(args,
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8),
                new TableSync(downloader, cache(dir)), library(dir));
    }

    private static TableCache cache(Path dir) {
        return new TableCache(dir.resolve("tables"));
    }

    private static LibraryCache library(Path dir) {
        return new LibraryCache(dir.resolve("library.json"));
    }

    /** 표준 출력. 줄바꿈은 OS와 상관없이 {@code \n}으로 맞춘다. */
    private String out() {
        return out.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

    private static Path chart(Path dir) throws IOException {
        return Files.writeString(dir.resolve("chart.bms"),
                String.join("\r\n", "#TITLE Moon", "#ARTIST Artist", "#00111:01"));
    }

    private static String md5(Path bms) throws IOException {
        return ChartHash.of(Files.readAllBytes(bms)).md5();
    }

    /** 표 페이지 주소에서 header를 바로 돌려주고, data는 페이지 옆의 data.json. */
    private void serve(BuiltInTable table, String md5, String level) {
        URI page = table.page().orElseThrow();
        bodies.put(page, "{\"data_url\":\"data.json\"}");
        bodies.put(page.resolve("data.json"), "[{\"md5\":\"" + md5 + "\",\"level\":\"" + level + "\"}]");
    }

    @Test
    void convertsAndPrintsReport(@TempDir Path dir) throws IOException {
        Path bms = Files.writeString(dir.resolve("chart.bms"), String.join("\r\n",
                "#TITLE Moon", "#ARTIST Artist",
                "#RANDOM 2", "#IF 1", "#00111:01", "#ENDIF", "#ENDRANDOM",
                "#00116:01", "#00211:010"));
        Path outputDir = dir.resolve("out");

        int code = run(dir, "--chart-only", bms.toString(), outputDir.toString());

        assertEquals(CommandLine.OK, code);
        assertEquals("", err());
        try (var files = Files.list(outputDir)) {
            Path osz = files.findFirst().orElseThrow();
            assertTrue(out().contains("변환 완료: " + osz.toAbsolutePath()));
        }
        assertTrue(out().contains("난이도표:\n  sl: 없음 (offline)\n"));
        assertTrue(out().contains("Version: Unlisted\n인코딩: UTF-8 (자동 판별)\n"));
        assertTrue(out().contains("버린 스크래치 노트: 1개"));
        assertTrue(out().contains("분기 선택: 1개\n  3행: #RANDOM 2 → 1\n"));
        assertTrue(out().contains("파싱 경고: 1개"));
        assertTrue(out().contains("채보 경고: 0개"));
        assertTrue(out().contains("배경: 없음\n음원: 없음 (채보만 변환)\n"));
    }

    @Test
    void usesCachedLevels(@TempDir Path dir) throws IOException {
        Path bms = chart(dir);
        cache(dir).save(BuiltInTable.STELLA, List.of(new TableEntry(md5(bms), null, "12", "Moon", "Artist")));

        assertEquals(CommandLine.OK, run(dir, "--chart-only", bms.toString(), dir.resolve("out").toString()));

        assertTrue(out().contains("  st: 캐시 1개\n"));
        assertTrue(out().contains("Version: st12\n"));
        assertTrue(Files.isRegularFile(dir.resolve("out").resolve("Artist - Moon [st12].osz")));
    }

    // ---- --sync ----

    @Test
    void syncOnlyDownloadsAllTables(@TempDir Path dir) throws IOException {
        String md5 = "0".repeat(32);
        for (BuiltInTable table : List.of(BuiltInTable.SATELLITE, BuiltInTable.STELLA, BuiltInTable.DYSTOPIA,
                BuiltInTable.DELAYJOY)) {
            serve(table, md5, "1");
        }

        assertEquals(CommandLine.OK, run(dir, "--sync"));

        assertEquals("난이도표:\n  sl: 받음 1개\n  st: 받음 1개\n  dy: 받음 1개\n  dl: 받음 1개\n", out());
        assertEquals("", err());
        assertTrue(Files.isRegularFile(cache(dir).file(BuiltInTable.DELAYJOY)));
    }

    @Test
    void syncOnlyFailsWhenAnyTableFails(@TempDir Path dir) {
        serve(BuiltInTable.STELLA, "0".repeat(32), "1");

        assertEquals(CommandLine.FAILED, run(dir, "--sync"));

        assertTrue(out().contains("  st: 받음 1개\n"));
        assertTrue(out().contains("  dl: 없음 (offline)\n"));
        assertTrue(err().startsWith("받지 못한 난이도표가 있습니다."));
    }

    @Test
    void syncBeforeConvertRefreshesCache(@TempDir Path dir) throws IOException {
        Path bms = chart(dir);
        cache(dir).save(BuiltInTable.STELLA, List.of(new TableEntry(md5(bms), null, "7", "", "")));
        serve(BuiltInTable.STELLA, md5(bms), "8");

        assertEquals(CommandLine.OK, run(dir, "--sync", "--chart-only", bms.toString(), dir.resolve("out").toString()));

        assertTrue(out().contains("  st: 받음 1개\n"));
        assertTrue(out().contains("  sl: 없음 (offline)\n"));
        assertTrue(out().contains("Version: st8\n"));
    }

    // ---- 스캔 ----

    /** {@code dir/bms}에 7키 채보 1개와 5키 채보 1개를 만든다. */
    private static Path bmsFolder(Path dir) throws IOException {
        Path song = Files.createDirectories(dir.resolve("bms/[아티스트] 黒鳶"));
        Files.writeString(song.resolve("seven.bms"), "#TITLE Seven\n#00118:01");
        Files.writeString(song.resolve("five.bme"), "#TITLE Five\n#00111:01");
        return dir.resolve("bms");
    }

    @Test
    void scanPrintsSummaryAndSavesCache(@TempDir Path dir) throws IOException {
        Path bms = bmsFolder(dir);

        assertEquals(CommandLine.OK, run(dir, "--scan", bms.toString()));

        assertTrue(out().contains("스캔한 폴더: 1개\n  " + bms.toAbsolutePath() + "\n"));
        assertTrue(out().contains("채보: 2개 (새로 읽음 2, 캐시 0)\n7키: 1개\n캐시에서 뺀 파일: 0개\n"));
        assertTrue(out().contains("읽지 못한 파일·폴더: 0개\n"));
        assertEquals(2, library(dir).load().files().size());
        assertEquals("", err());
    }

    @Test
    void rescanUsesCache(@TempDir Path dir) throws IOException {
        Path bms = bmsFolder(dir);
        run(dir, "--scan", bms.toString());
        out.reset();

        assertEquals(CommandLine.OK, run(dir, "--scan", bms.toString()));

        assertTrue(out().contains("채보: 2개 (새로 읽음 0, 캐시 2)"));
    }

    @Test
    void scanKeepsOnlyGivenFolders(@TempDir Path dir) throws IOException {
        Path bms = bmsFolder(dir);
        Path other = Files.createDirectories(dir.resolve("other"));
        Files.writeString(other.resolve("a.bms"), "#00118:01");
        run(dir, "--scan", bms.toString(), other.toString());
        out.reset();

        assertEquals(CommandLine.OK, run(dir, "--scan", other.toString()));

        assertTrue(out().contains("채보: 1개 (새로 읽음 0, 캐시 1)\n7키: 1개\n캐시에서 뺀 파일: 2개\n"));
        assertEquals(1, library(dir).load().files().size());
    }

    @Test
    void scanWithoutFolderPrintsUsage(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "--scan"));
        assertTrue(err().startsWith("사용법:"));
    }

    @Test
    void scanMissingFolderFailsWithoutSaving(@TempDir Path dir) throws IOException {
        Path bms = bmsFolder(dir);

        assertEquals(CommandLine.FAILED, run(dir, "--scan", bms.toString(), dir.resolve("none").toString()));

        assertTrue(err().startsWith("폴더를 찾을 수 없음: "));
        assertEquals("", out());
        assertFalse(Files.exists(dir.resolve("library.json")));
    }

    @Test
    void scanFileInsteadOfFolderFails(@TempDir Path dir) throws IOException {
        Path file = Files.writeString(dir.resolve("a.bms"), "#00118:01");

        assertEquals(CommandLine.FAILED, run(dir, "--scan", file.toString()));
        assertTrue(err().startsWith("폴더가 아님: "));
    }

    @Test
    void scanExplainsQuestionMarkInPath(@TempDir Path dir) {
        // 코드 페이지에 없는 글자가 '?'로 바뀐 인자 (Windows에서는 경로로 쓸 수 없는 글자라 잘못된 경로로 나온다)
        assertEquals(CommandLine.FAILED, run(dir, "--scan", dir + "/[うまるつふり] ?鳶"));
        assertTrue(err().contains("명령줄에서 글자가 깨진 것일 수 있습니다"));
    }

    @Test
    void scanRecoversFromBrokenCache(@TempDir Path dir) throws IOException {
        Path bms = bmsFolder(dir);
        Files.writeString(dir.resolve("library.json"), "broken");

        assertEquals(CommandLine.OK, run(dir, "--scan", bms.toString()));

        assertTrue(err().startsWith("스캔 캐시가 깨져서 처음부터 스캔합니다:"));
        assertTrue(out().contains("채보: 2개 (새로 읽음 2, 캐시 0)"));
        assertEquals(2, library(dir).load().files().size());
    }

    // ---- 검색 ----

    @Test
    void searchShowsLevelsFromTableCache(@TempDir Path dir) throws IOException {
        Path bms = bmsFolder(dir);
        run(dir, "--scan", bms.toString());
        Path seven = bms.resolve("[아티스트] 黒鳶/seven.bms");
        cache(dir).save(BuiltInTable.STELLA, List.of(new TableEntry(md5(seven), null, "12", "Seven", "")));
        out.reset();

        assertEquals(CommandLine.OK, run(dir, "--search", "ST12"));

        assertTrue(out().contains("  st: 캐시 1개\n"));
        assertTrue(out().contains("검색어: ST12\n결과: 1개 (7키 1개 중, "));
        assertTrue(out().contains("  st12 | Seven | \n"));
    }

    @Test
    void searchJoinsWordsAndListsOnlySevenKey(@TempDir Path dir) throws IOException {
        Path bms = bmsFolder(dir);
        run(dir, "--scan", bms.toString());
        out.reset();

        // 인자 여러 개는 단어 여러 개라 모두 맞아야 한다. five.bme는 5키라 목록에 없다
        assertEquals(CommandLine.OK, run(dir, "--search", "sev", "five"));
        assertTrue(out().contains("검색어: sev five\n결과: 0개"));
        out.reset();

        assertEquals(CommandLine.OK, run(dir, "--search"));
        assertTrue(out().contains("결과: 1개 (7키 1개 중, "));
        assertTrue(out().contains("  Unlisted | Seven | \n"));
    }

    @Test
    void searchShowsFirstResultsOnly(@TempDir Path dir) throws IOException {
        Path bms = Files.createDirectories(dir.resolve("bms"));
        for (int i = 0; i < CommandLine.SHOWN_RESULTS + 5; i++) {
            Files.writeString(bms.resolve(i + ".bms"), "#TITLE Song " + i + "\n#00118:01");
        }
        run(dir, "--scan", bms.toString());
        out.reset();

        assertEquals(CommandLine.OK, run(dir, "--search", "song"));

        assertTrue(out().contains("결과: 25개"));
        assertTrue(out().contains("  … 외 5개\n"));
    }

    @Test
    void searchWithoutScanFails(@TempDir Path dir) {
        assertEquals(CommandLine.FAILED, run(dir, "--search", "moon"));
        assertTrue(err().contains("먼저 --scan으로 스캔해 주세요"));
    }

    @Test
    void searchWithBrokenCacheFails(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("library.json"), "broken");

        assertEquals(CommandLine.FAILED, run(dir, "--search", "moon"));
        assertTrue(err().startsWith("스캔 캐시가 깨졌습니다."));
    }

    // ---- --encoding ----

    /** 반각 가타카나만 있는 Shift_JIS 파일. 자동 판별은 EUC-KR로 틀린다. */
    private static Path halfwidthKatakana(Path dir) throws IOException {
        String text = String.join("\r\n", "#TITLE ｶﾀｶﾅ", "#ARTIST ｱｰﾃｨｽﾄ", "#00111:01");
        return Files.write(dir.resolve("kana.bms"), text.getBytes(TextEncoding.SHIFT_JIS.charset()));
    }

    @Test
    void convertsWithChosenEncoding(@TempDir Path dir) throws IOException {
        Path bms = halfwidthKatakana(dir);
        Path outputDir = dir.resolve("out");

        assertEquals(CommandLine.OK, run(dir, "--encoding", "shift_jis", "--chart-only", bms.toString(),
                outputDir.toString()));

        assertEquals("", err());
        assertTrue(out().contains("인코딩: Shift_JIS (직접 지정)\n"));
        String osz = "ｱｰﾃｨｽﾄ - ｶﾀｶﾅ [Unlisted] (" + md5(bms).substring(0, 8) + ").osz";
        assertTrue(Files.isRegularFile(outputDir.resolve(osz)));
    }

    @Test
    void encodingOptionCanComeAfterFiles(@TempDir Path dir) throws IOException {
        Path bms = halfwidthKatakana(dir);

        assertEquals(CommandLine.OK, run(dir, "--sync", bms.toString(), dir.resolve("out").toString(),
                "--encoding", "Shift_JIS", "--chart-only"));

        assertTrue(out().contains("인코딩: Shift_JIS (직접 지정)\n"));
    }

    @Test
    void unknownEncodingPrintsNames(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "--encoding", "sjis", "a.bms", "out"));
        assertEquals("알 수 없는 인코딩: sjis (UTF-8, Shift_JIS, EUC-KR 중 하나)", err().strip());
        assertEquals("", out());
    }

    @Test
    void encodingNeedsNameAndConversion(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "a.bms", "out", "--encoding"));
        assertEquals(CommandLine.USAGE, run(dir, "--sync", "--encoding", "utf-8"));
        assertEquals(CommandLine.USAGE, run(dir, "--scan", dir.toString(), "--encoding", "utf-8"));
        assertEquals(CommandLine.USAGE, run(dir, "--search", "moon", "--encoding", "utf-8"));
        assertTrue(err().startsWith("사용법:"));
        assertEquals("", out());
    }

    // ---- 음원 ----

    @Test
    void conversionWithoutFfmpegFailsWithHint(@TempDir Path dir) throws IOException {
        Path bms = chart(dir);
        Path outputDir = dir.resolve("out");

        assertEquals(CommandLine.FAILED,
                run(dir, bms.toString(), outputDir.toString(), "--ffmpeg", "no-such-ffmpeg-bms2mania"));

        assertTrue(err().startsWith("ffmpeg를 실행할 수 없음: no-such-ffmpeg-bms2mania"), err());
        assertTrue(err().contains("--chart-only"), err());
        assertEquals("", out()); // 표를 읽기 전에 멈춘다
        assertFalse(Files.exists(outputDir));
    }

    @Test
    void chartOnlyIsOnlyForConversionWithoutFfmpeg(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "--chart-only", "a.bms", "out", "--ffmpeg", "ffmpeg"));
        assertEquals(CommandLine.USAGE, run(dir, "--chart-only", "--keysounds", "a.bms"));
        assertEquals(CommandLine.USAGE, run(dir, "--chart-only", "--scan", dir.toString()));
        assertEquals(CommandLine.USAGE, run(dir, "--chart-only", "--search", "moon"));
        assertEquals(CommandLine.USAGE, run(dir, "--sync", "--chart-only"));
        assertEquals("", out());
    }

    // ---- 키음 확인 ----

    /** kick.wav만 있고 lost.wav는 없는 곡. 04는 #WAV 정의가 없고, 03은 쓰지 않는다. */
    private static Path keysoundChart(Path dir) throws IOException {
        Files.writeString(dir.resolve("kick.wav"), "");
        return Files.writeString(dir.resolve("chart.bms"), String.join("\r\n",
                "#WAV01 kick.wav", "#WAV02 lost.wav", "#WAV03 unused.wav", "#00101:01", "#00111:0204"));
    }

    @Test
    void keysoundsListsMissingFilesBeforeFfmpegFails(@TempDir Path dir) throws IOException {
        Path bms = keysoundChart(dir);

        assertEquals(CommandLine.FAILED,
                run(dir, "--keysounds", bms.toString(), "--ffmpeg", "no-such-ffmpeg-bms2mania"));

        assertTrue(out().contains("소리를 내는 ID: 3개 (찾음 1, 못 찾음 1, 정의 없음 1)\n"), out());
        assertTrue(out().contains("못 찾은 파일: 1개\n  02 lost.wav\n"), out());
        assertTrue(err().startsWith("ffmpeg를 실행할 수 없음: no-such-ffmpeg-bms2mania"), err());
    }

    @Test
    void keysoundsReadsNamesWithDetectedEncoding(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("黒鳶.wav"), "");
        String text = String.join("\r\n", "#WAV01 黒鳶.wav", "#00111:01");
        Path bms = Files.write(dir.resolve("kuro.bms"), text.getBytes(TextEncoding.SHIFT_JIS.charset()));

        run(dir, "--keysounds", bms.toString(), "--ffmpeg", "no-such-ffmpeg-bms2mania");

        assertTrue(out().contains("인코딩: Shift_JIS (자동 판별)\n"), out());
        assertTrue(out().contains("(찾음 1, 못 찾음 0, 정의 없음 0)"), out());
    }

    @Test
    void keysoundsWithMissingBmsFails(@TempDir Path dir) {
        assertEquals(CommandLine.FAILED, run(dir, "--keysounds", dir.resolve("none.bms").toString()));
        assertTrue(err().startsWith("BMS 파일을 찾을 수 없음:"));
    }

    @Test
    void keysoundsNeedsOneFile(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "--keysounds"));
        assertEquals(CommandLine.USAGE, run(dir, "--keysounds", "a.bms", "b.bms"));
        assertEquals(CommandLine.USAGE, run(dir, "--keysounds", "a.bms", "--ffmpeg"));
        assertEquals(CommandLine.USAGE, run(dir, "--keysounds", "a.bms", "--ffmpeg", " "));
        assertEquals("", out());
    }

    @Test
    void ffmpegOptionIsForConversionAndKeysounds(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "--scan", dir.toString(), "--ffmpeg", "ffmpeg"));
        assertEquals(CommandLine.USAGE, run(dir, "--search", "moon", "--ffmpeg", "ffmpeg"));
        assertEquals(CommandLine.USAGE, run(dir, "--sync", "--ffmpeg", "ffmpeg"));
        assertEquals(CommandLine.USAGE, run(dir, "a.bms", "out", "--ffmpeg", " "));
        assertEquals("", out());
    }

    @Test
    void wavOptionIsOnlyForKeysoundsAndNeedsAPath(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "--wav", "out.wav", "a.bms", "out"));
        assertEquals(CommandLine.USAGE, run(dir, "--keysounds", "a.bms", "--wav"));
        assertEquals(CommandLine.USAGE, run(dir, "--keysounds", "a.bms", "--wav", " "));
        assertEquals("", out());
    }

    @Test
    void keysoundsWithoutFfmpegWritesNoWav(@TempDir Path dir) throws IOException {
        Path bms = keysoundChart(dir);
        Path wav = dir.resolve("mix.wav");

        assertEquals(CommandLine.FAILED, run(dir, "--keysounds", bms.toString(),
                "--ffmpeg", "no-such-ffmpeg-bms2mania", "--wav", wav.toString()));

        assertTrue(out().contains("소리 이벤트: 3개\n"), out()); // 01, 02, 04 (03은 쓰지 않음)
        assertFalse(Files.exists(wav));
    }

    // ---- 인자 오류 ----

    @Test
    void wrongArgumentCountPrintsUsage(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "only-one"));
        assertTrue(err().startsWith("사용법:"));
        assertEquals("", out());
    }

    @Test
    void unknownOptionPrintsUsage(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "--force", "a.bms", "out"));
        assertTrue(err().startsWith("사용법:"));
        assertEquals("", out());
    }

    @Test
    void missingBmsFileFails(@TempDir Path dir) {
        assertEquals(CommandLine.FAILED, run(dir, dir.resolve("none.bms").toString(), dir.toString()));
        assertTrue(err().startsWith("BMS 파일을 찾을 수 없음:"));
        assertEquals("", out());
    }

    @Test
    void outputPathThatIsAFileFails(@TempDir Path dir) throws IOException {
        Path bms = Files.writeString(dir.resolve("chart.bms"), "#00111:01");
        Path file = Files.writeString(dir.resolve("not-a-folder"), "");

        assertEquals(CommandLine.FAILED, run(dir, "--chart-only", bms.toString(), file.toString()));
        assertTrue(err().startsWith("변환 실패:"), err());
    }
}
