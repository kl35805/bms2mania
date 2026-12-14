package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandLineTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(String... args) {
        return CommandLine.run(args,
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    /** 표준 출력. 줄바꿈은 OS와 상관없이 {@code \n}으로 맞춘다. */
    private String out() {
        return out.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private String err() {
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void convertsAndPrintsReport(@TempDir Path dir) throws IOException {
        Path bms = Files.writeString(dir.resolve("chart.bms"), String.join("\r\n",
                "#TITLE Moon", "#ARTIST Artist",
                "#RANDOM 2", "#IF 1", "#00111:01", "#ENDIF", "#ENDRANDOM",
                "#00116:01", "#00211:010"));
        Path outputDir = dir.resolve("out");

        int code = run(bms.toString(), outputDir.toString());

        assertEquals(CommandLine.OK, code);
        assertEquals("", err());
        try (var files = Files.list(outputDir)) {
            Path osz = files.findFirst().orElseThrow();
            assertTrue(out().contains("변환 완료: " + osz.toAbsolutePath()));
        }
        assertTrue(out().contains("버린 스크래치 노트: 1개"));
        assertTrue(out().contains("분기 선택: 1개\n  3행: #RANDOM 2 → 1\n"));
        assertTrue(out().contains("파싱 경고: 1개"));
        assertTrue(out().contains("채보 경고: 0개"));
    }

    @Test
    void wrongArgumentCountPrintsUsage() {
        assertEquals(CommandLine.USAGE, run("only-one"));
        assertTrue(err().startsWith("사용법:"));
        assertEquals("", out());
    }

    @Test
    void missingBmsFileFails(@TempDir Path dir) {
        assertEquals(CommandLine.FAILED, run(dir.resolve("none.bms").toString(), dir.toString()));
        assertTrue(err().startsWith("BMS 파일을 찾을 수 없음:"));
        assertEquals("", out());
    }

    @Test
    void outputPathThatIsAFileFails(@TempDir Path dir) throws IOException {
        Path bms = Files.writeString(dir.resolve("chart.bms"), "#00111:01");
        Path file = Files.writeString(dir.resolve("not-a-folder"), "");

        assertEquals(CommandLine.FAILED, run(bms.toString(), file.toString()));
        assertTrue(err().startsWith("변환 실패:"));
    }
}
