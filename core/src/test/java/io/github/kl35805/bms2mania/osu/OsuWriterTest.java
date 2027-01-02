package io.github.kl35805.bms2mania.osu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.chart.Chart;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.chart.Position;

class OsuWriterTest {

    private static OsuWriter.Result write(String... lines) {
        return OsuWriter.write(Chart.from(BmsParser.parse(String.join("\n", lines))), "Unlisted", "");
    }

    private static List<String> lines(OsuWriter.Result result) {
        return List.of(result.text().split("\r\n"));
    }

    /** {@code [section]} 다음 줄부터 빈 줄 전까지. */
    private static List<String> section(OsuWriter.Result result, String name) {
        List<String> lines = lines(result);
        List<String> body = new ArrayList<>();
        for (int i = lines.indexOf("[" + name + "]") + 1; i < lines.size() && !lines.get(i).isEmpty(); i++) {
            body.add(lines.get(i));
        }
        return body;
    }

    // ---- 파일 형식 ----

    @Test
    void startsWithVersionAndUsesCrlf() {
        String text = write("#00111:01").text();

        assertTrue(text.startsWith("osu file format v14\r\n"));
        assertTrue(text.endsWith("\r\n"));
        assertEquals(text.split("\n").length, text.split("\r\n").length); // LF만 있는 줄이 없다
    }

    @Test
    void writesSectionsInOrder() {
        List<String> lines = lines(write("#00111:01"));

        List<Integer> indexes = List.of("[General]", "[Metadata]", "[Difficulty]", "[Events]",
                "[TimingPoints]", "[HitObjects]").stream().map(lines::indexOf).toList();
        assertTrue(indexes.get(0) > 0);
        assertEquals(indexes.stream().sorted().toList(), indexes);
    }

    @Test
    void writesManiaSettings() {
        OsuWriter.Result result = write("#00111:01");

        assertTrue(section(result, "General").containsAll(List.of(
                "AudioFilename: audio.mp3", "PreviewTime: -1", "Mode: 3")));
        assertTrue(section(result, "Difficulty").containsAll(List.of(
                "CircleSize:7", "OverallDifficulty:8", "HPDrainRate:7")));
    }

    @Test
    void writesMetadataAsIs() {
        OsuWriter.Result result = write("#TITLE ムーン", "#SUBTITLE [ANOTHER]", "#ARTIST 아티스트", "#00111:01");

        assertTrue(section(result, "Metadata").containsAll(List.of(
                "Title:ムーン [ANOTHER]", "TitleUnicode:ムーン [ANOTHER]",
                "Artist:아티스트", "ArtistUnicode:아티스트",
                "Creator:bms2mania", "Version:Unlisted")));
    }

    @Test
    void writesVersionAndTags() {
        Chart chart = Chart.from(BmsParser.parse("#00111:01"));

        OsuWriter.Result result = OsuWriter.write(chart, "st12 \u00B7 dy7", "st12 dy7");

        assertTrue(section(result, "Metadata").containsAll(List.of("Version:st12 \u00B7 dy7", "Tags:st12 dy7")));
    }

    @Test
    void writesNoEventWithoutBackground() {
        assertEquals(List.of(), section(write("#00111:01"), "Events"));
    }

    @Test
    void writesBackgroundEvent() {
        Chart chart = Chart.from(BmsParser.parse("#00111:01"));

        OsuWriter.Result result = OsuWriter.write(chart, "Unlisted", "", Optional.of("bg.png"));

        assertEquals(List.of("0,0,\"bg.png\",0,0"), section(result, "Events"));
    }

    // ---- 빨간선 ----

    @Test
    void writesRedLinesUpToLastNoteMeasure() {
        // 마디 001에서 BPM 240, 노트는 마디 002 → 마디 000~002 시작마다 빨간선
        OsuWriter.Result result = write("#BPM 120", "#00103:F0", "#00211:01");

        assertEquals(List.of(
                "0,500,4,1,1,100,1,0",
                "2000,250,4,1,1,100,1,0",
                "3000,250,4,1,1,100,1,0"), section(result, "TimingPoints"));
    }

    @Test
    void keepsShortWarpWithFractionalMillisecond() {
        // 마디 001에서 BPM 60000(1박 1ms), 1/16 지점(0.25ms 뒤)에서 다시 BPM 120
        OsuWriter.Result result = write("#BPM 120", "#BPM01 60000", "#00108:01",
                "#00103:00780000000000000000000000000000");

        assertEquals(List.of(
                "0,500,4,1,1,100,1,0",
                "2000,1,4,1,1,100,1,0",
                "2000.25,500,4,1,1,100,1,8"), section(result, "TimingPoints"));
    }

    @Test
    void writesStopAsFreezeAndResume() {
        // 마디 001 시작에 2000ms 정지
        OsuWriter.Result result = write("#BPM 120", "#STOP01 192", "#00109:01", "#00111:01");

        assertEquals(List.of(
                "0,500,4,1,1,100,1,0",
                "2000,999999999,4,1,1,100,1,0",
                "4000,500,4,1,1,100,1,8"), section(result, "TimingPoints"));
    }

    // ---- 노트 ----

    @Test
    void writesTapAndHold() {
        OsuWriter.Result result = write("#BPM 120", "#00111:01", "#00251:0203");

        assertEquals(List.of(
                "36,192,2000,1,0,0:0:0:0:",
                "36,192,4000,128,0,5000:0:0:0:0:"), section(result, "HitObjects"));
    }

    @Test
    void mapsLanesToColumnCenters() {
        assertEquals(List.of(36, 109, 182, 256, 329, 402, 475),
                IntStream.range(0, 7).map(OsuWriter::laneX).boxed().toList());
    }

    @Test
    void roundsTimeToMillisecond() {
        OsuWriter.Result result = write("#BPM 120", "#00111:000100"); // 2000 + 2000/3

        assertEquals(List.of("36,192,2667,1,0,0:0:0:0:"), section(result, "HitObjects"));
    }

    @Test
    void movesNoteTimeAfterWarp() {
        // 3박부터 1박을 0.06ms 만에 지나감 → 마디 001 = 1500.06ms, 반올림(1500)은 순간 이동 전이라 1501
        OsuWriter.Result result = write("#BPM 120", "#BPM01 1000000", "#BPM02 120",
                "#00008:00000001", "#00108:02", "#00111:01");

        assertEquals(List.of("36,192,1501,1,0,0:0:0:0:"), section(result, "HitObjects"));
    }

    @Test
    void appliesStopToLaterNotesOnly() {
        // 마디 001 시작에 2000ms 정지: 같은 위치 노트는 정지 전, 다음 마디 노트는 2000ms 뒤
        OsuWriter.Result result = write("#BPM 120", "#STOP01 192", "#00109:01", "#00111:01", "#00211:01");

        assertEquals(List.of(
                "36,192,2000,1,0,0:0:0:0:",
                "36,192,6000,1,0,0:0:0:0:"), section(result, "HitObjects"));
    }

    @Test
    void writesTooShortHoldAsTap() {
        // BPM 60000: 1마디 4ms, 롱노트 길이 1/16마디 = 0.25ms → 정수 ms로 바꾸면 길이 0
        OsuWriter.Result result = write("#BPM 60000", "#00151:01020000000000000000000000000000");

        assertEquals(List.of("36,192,4,1,0,0:0:0:0:"), section(result, "HitObjects"));
        assertEquals(List.of(new ChartWarning(Position.start(1), "길이가 1ms보다 짧은 롱노트 (일반 노트로 처리)")),
                result.warnings());
    }

    // ---- 가까운 노트 정리 ----

    @Test
    void reportsNoSpacingForNormalChart() {
        OsuWriter.Result result = write("#BPM 120", "#00111:0101", "#00112:01");

        assertEquals(new OsuWriter.Spacing(0, 0, 0), result.spacing());
    }

    @Test
    void shiftsNotesCloserThanTwoMilliseconds() {
        // BPM 60000: 1마디 4ms → 1ms 간격 노트 4개 (4, 5, 6, 7ms) → 4, 6, 8, 10ms
        OsuWriter.Result result = write("#BPM 60000", "#00111:01010101");

        assertEquals(List.of(
                "36,192,4,1,0,0:0:0:0:",
                "36,192,6,1,0,0:0:0:0:",
                "36,192,8,1,0,0:0:0:0:",
                "36,192,10,1,0,0:0:0:0:"), section(result, "HitObjects"));
        assertEquals(new OsuWriter.Spacing(3, 0, 3), result.spacing());
    }

    // ---- 숫자 ----

    @Test
    void writesDecimalWithoutExponent() {
        assertEquals("500", OsuWriter.decimal(500.0));
        assertEquals("0.5", OsuWriter.decimal(0.5));
        assertEquals("10000000", OsuWriter.decimal(1.0E7));
        assertEquals("342.85714285714283", OsuWriter.decimal(60000 / 175.0));
    }
}
