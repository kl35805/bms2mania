package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    /** 캐시는 {@code dir/tables}에 두고, 표는 가짜 사이트에서 받는다. */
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
                new TableSync(downloader, cache(dir)));
    }

    private static TableCache cache(Path dir) {
        return new TableCache(dir.resolve("tables"));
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

    @Test
    void convertsAndPrintsReport(@TempDir Path dir) throws IOException {
        Path bms = Files.writeString(dir.resolve("chart.bms"), String.join("\r\n",
                "#TITLE Moon", "#ARTIST Artist",
                "#RANDOM 2", "#IF 1", "#00111:01", "#ENDIF", "#ENDRANDOM",
                "#00116:01", "#00211:010"));
        Path outputDir = dir.resolve("out");

        int code = run(dir, bms.toString(), outputDir.toString());

        assertEquals(CommandLine.OK, code);
        assertEquals("", err());
        try (var files = Files.list(outputDir)) {
            Path osz = files.findFirst().orElseThrow();
            assertTrue(out().contains("변환 완료: " + osz.toAbsolutePath()));
        }
        assertTrue(out().contains("난이도표:\n  sl: 없음 (offline)\n"));
        assertTrue(out().contains("Version: Unlisted\n"));
        assertTrue(out().contains("버린 스크래치 노트: 1개"));
        assertTrue(out().contains("분기 선택: 1개\n  3행: #RANDOM 2 → 1\n"));
        assertTrue(out().contains("파싱 경고: 1개"));
        assertTrue(out().contains("채보 경고: 0개"));
    }

    @Test
    void usesCachedLevels(@TempDir Path dir) throws IOException {
        Path bms = chart(dir);
        cache(dir).save(BuiltInTable.STELLA, List.of(new TableEntry(md5(bms), null, "12", "Moon", "Artist")));

        assertEquals(CommandLine.OK, run(dir, bms.toString(), dir.resolve("out").toString()));

        assertTrue(out().contains("  st: 캐시 1개\n"));
        assertTrue(out().contains("Version: st12\n"));
        assertTrue(Files.isRegularFile(dir.resolve("out").resolve("Artist - Moon [st12].osz")));
    }

    @Test
    void wrongArgumentCountPrintsUsage(@TempDir Path dir) {
        assertEquals(CommandLine.USAGE, run(dir, "only-one"));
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

        assertEquals(CommandLine.FAILED, run(dir, bms.toString(), file.toString()));
        assertTrue(err().startsWith("변환 실패:"));
    }
}
