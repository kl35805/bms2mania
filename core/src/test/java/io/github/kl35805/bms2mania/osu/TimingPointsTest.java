package io.github.kl35805.bms2mania.osu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.chart.Position;
import io.github.kl35805.bms2mania.chart.TimingEngine;

class TimingPointsTest {

    private static final double DELTA = 1e-9;

    private static TimingPoints points(int lastMeasure, String... lines) {
        return TimingPoints.of(TimingEngine.build(BmsParser.parse(String.join("\n", lines))), lastMeasure);
    }

    // ---- 마디 ----

    @Test
    void writesLineAtEveryMeasureStart() {
        assertEquals(List.of(
                "0,500,4,1,0,100,1,0",
                "2000,500,4,1,0,100,1,0",
                "4000,500,4,1,0,100,1,0"), points(2, "#BPM 120").lines());
    }

    @Test
    void meterIsMeasureBeatsRoundedUp() {
        List<TimingPoints.Point> points = points(3, "#00102:0.75", "#00202:1.1").points();

        assertEquals(List.of(4, 3, 5, 4), points.stream().map(TimingPoints.Point::meter).toList());
    }

    // ---- BPM 변경 ----

    @Test
    void bpmChangeMidMeasureOmitsFirstBarline() {
        assertEquals(List.of(
                "0,500,4,1,0,100,1,0",
                "1000,250,4,1,0,100,1,8", // 마디 중간: 마디선 생략
                "1500,250,4,1,0,100,1,0"), // 다음 마디 시작에서 마디선이 다시 맞춰짐
                points(1, "#BPM 120", "#00003:00F0").lines());
    }

    @Test
    void bpmChangeAtMeasureStartReplacesMeasureLine() {
        assertEquals(List.of("0,500,4,1,0,100,1,0", "2000,250,4,1,0,100,1,0"),
                points(1, "#BPM 120", "#00103:F0").lines());
    }

    @Test
    void keepsFractionalMillisecond() {
        // 120 BPM에서 1/3 마디 = 666.666...ms
        String line = points(0, "#BPM 120", "#00003:00F000").lines().get(1);

        assertTrue(line.startsWith("666.666"), line);
    }

    // ---- STOP ----

    @Test
    void stopWritesFreezeAndResume() {
        // 120 BPM, 마디 중간(1000ms)에서 96/192 마디 = 1000ms 정지
        assertEquals(List.of(
                "0,500,4,1,0,100,1,0",
                "1000,999999999,4,1,0,100,1,8",
                "2000,500,4,1,0,100,1,8",
                "3000,500,4,1,0,100,1,0"),
                points(1, "#BPM 120", "#STOP01 96", "#00009:0001").lines());
    }

    @Test
    void stopAtBpmChangeResumesWithNewBpm() {
        // 같은 위치: BPM 240으로 바꾼 뒤 정지 → 정지 빨간선만 남고, 재개는 240 BPM
        assertEquals(List.of(
                "0,500,4,1,0,100,1,0",
                "1000,999999999,4,1,0,100,1,8",
                "1500,250,4,1,0,100,1,8",
                "2000,250,4,1,0,100,1,0"),
                points(1, "#BPM 120", "#STOP01 96", "#00003:00F0", "#00009:0001").lines());
    }

    // ---- 그려지는 위치 ----

    @Test
    void beatStaysDuringStop() {
        TimingPoints points = points(1, "#BPM 120", "#STOP01 96", "#00009:0001");

        assertEquals(2, points.beatAt(1000), DELTA);
        assertEquals(2, points.beatAt(1500), 1e-6);
        assertEquals(3, points.beatAt(2500), 1e-6);
    }

    @Test
    void noteTimeAvoidsLandingBeforeWarp() {
        // 1500ms(3박)부터 1박을 1000000 BPM으로 0.06ms 만에 지나감 → 마디 001 = 1500.06ms
        // 반올림한 1500ms는 순간 이동 전(3박)이라 1박 아래에 그려지므로 1501ms를 쓴다
        TimingPoints points = points(1, "#BPM 120", "#BPM01 1000000", "#BPM02 120",
                "#00008:00000001", "#00108:02");

        assertEquals(1501, points.noteTime(Position.start(1)));
        assertEquals(4, points.beatAt(1501), 0.01);
    }

    @Test
    void noteTimeIsRoundedOtherwise() {
        TimingPoints points = points(0, "#BPM 120");

        assertEquals(667, points.noteTime(new Position(0, 1, 3))); // 666.666...ms
        assertEquals(0, points.noteTime(Position.start(0)));
    }
}
