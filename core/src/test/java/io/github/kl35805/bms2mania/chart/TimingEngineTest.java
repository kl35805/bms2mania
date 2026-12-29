package io.github.kl35805.bms2mania.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.BmsParser;

class TimingEngineTest {

    private static final double DELTA = 1e-9;

    private static Timing timing(String... lines) {
        return TimingEngine.build(BmsParser.parse(String.join("\n", lines)));
    }

    private static double millis(Timing timing, int measure, int index, int size) {
        return timing.millisAt(new Position(measure, index, size));
    }

    // ---- BPM 고정 ----

    @Test
    void constantBpm() {
        Timing timing = timing("#BPM 120"); // 1박 = 500ms, 1마디 = 2000ms

        assertEquals(0, millis(timing, 0, 0, 1), DELTA);
        assertEquals(1000, millis(timing, 0, 1, 2), DELTA);
        assertEquals(2000, millis(timing, 1, 0, 1), DELTA);
    }

    @Test
    void bigLoveMeasure002Note() {
        // BIG LOVE [HEARTFUL] 마디 002의 6/32 노트: (8 + 0.75)박 × 60000 / 175
        assertEquals(3000, millis(timing("#BPM 175"), 2, 6, 32), DELTA);
    }

    @Test
    void usesDefaultBpmWithoutHeader() {
        assertEquals(4 * 60000.0 / 130, millis(timing(), 1, 0, 1), DELTA);
    }

    // ---- 마디 길이 ----

    @Test
    void measureLengthChangesOnlyThatMeasure() {
        Timing timing = timing("#BPM 120", "#00102:0.75"); // 마디 001만 3박

        assertEquals(2000, millis(timing, 1, 0, 1), DELTA);
        assertEquals(3500, millis(timing, 2, 0, 1), DELTA);
        assertEquals(5500, millis(timing, 3, 0, 1), DELTA);
        assertEquals(2750, millis(timing, 1, 1, 2), DELTA); // 3박의 절반 = 1.5박
    }

    @Test
    void measureBeatsFollowsMeasureLength() {
        Timing timing = timing("#00102:0.75", "#00202:1.5");

        assertEquals(4, timing.measureBeats(0), DELTA);
        assertEquals(3, timing.measureBeats(1), DELTA);
        assertEquals(6, timing.measureBeats(2), DELTA);
    }

    // ---- BPM 변경 ----

    @Test
    void channel03ChangesBpmMidMeasure() {
        Timing timing = timing("#BPM 120", "#00003:00F0"); // 1/2 지점에서 240 (F0)

        assertEquals(1000, millis(timing, 0, 1, 2), DELTA);
        assertEquals(1500, millis(timing, 1, 0, 1), DELTA); // 2박 × 500 + 2박 × 250
        assertEquals(List.of(
                new Timing.BpmChange(Position.start(0), 0, 120),
                new Timing.BpmChange(new Position(0, 1, 2), 1000, 240)),
                timing.bpmChanges());
    }

    @Test
    void channel08UsesBpmDefinition() {
        Timing timing = timing("#BPM 120", "#BPM01 240", "#00008:0001");

        assertEquals(1500, millis(timing, 1, 0, 1), DELTA);
    }

    @Test
    void channel08WinsOverChannel03AtSamePosition() {
        Timing timing = timing("#BPM 120", "#BPM01 60", "#00003:00F0", "#00008:0001");

        assertEquals(3000, millis(timing, 1, 0, 1), DELTA); // 2박 × 500 + 2박 × 1000
        assertEquals(List.of(
                new Timing.BpmChange(Position.start(0), 0, 120),
                new Timing.BpmChange(new Position(0, 1, 2), 1000, 60)),
                timing.bpmChanges());
    }

    // ---- STOP ----

    @Test
    void stopDelaysFollowingPositions() {
        Timing timing = timing("#BPM 120", "#STOP01 192", "#00009:0001"); // 192 × 1250 / 120 = 2000ms

        assertEquals(1000, millis(timing, 0, 1, 2), DELTA); // STOP 위치는 정지 시작 시각
        assertEquals(4000, millis(timing, 1, 0, 1), DELTA);
        assertEquals(List.of(new Timing.Stop(new Position(0, 1, 2), 1000, 2000)), timing.stops());
    }

    @Test
    void stopLengthFollowsCommandMemoExample() {
        // #BPM 60 + #STOP 48 = 1초
        Timing timing = timing("#BPM 60", "#STOP01 48", "#00009:01");

        assertEquals(1000, timing.stops().get(0).durationMillis(), DELTA);
    }

    @Test
    void bpmChangesBeforeStopAtSamePosition() {
        Timing timing = timing("#BPM 120", "#STOP01 48", "#00009:0001", "#00003:003C"); // 3C = 60

        assertEquals(1000, timing.stops().get(0).durationMillis(), DELTA); // 48 × 1250 / 60
        assertEquals(4000, millis(timing, 1, 0, 1), DELTA); // 1000 + 1000 + 2박 × 1000
    }

    @Test
    void fractionalStopIsUsedAsIs() {
        Timing timing = timing("#BPM 125", "#STOP01 0.5", "#00009:01");

        assertEquals(5, timing.stops().get(0).durationMillis(), DELTA);
    }

    // ---- 경고 ----

    @Test
    void undefinedBpmIsWarnedAndIgnored() {
        Timing timing = timing("#BPM 120", "#00008:0002");

        assertEquals(2000, millis(timing, 1, 0, 1), DELTA);
        assertEquals(List.of(new ChartWarning(new Position(0, 1, 2), "정의되지 않은 BPM 02")),
                timing.warnings());
    }

    @Test
    void undefinedStopIsWarnedAndIgnored() {
        Timing timing = timing("#BPM 120", "#00009:00FD");

        assertEquals(2000, millis(timing, 1, 0, 1), DELTA);
        assertEquals(1, timing.warnings().size());
        assertEquals(List.of(), timing.stops());
    }

    @Test
    void negativeBpmDefinitionIsIgnored() {
        // paraoka - L9의 U9 차분 3번 분기: #BPM03 -45 (파서가 버린 정의를 참조)
        Timing timing = timing("#BPM 123", "#BPM03 -45", "#00008:03");

        assertEquals(4 * 60000.0 / 123, millis(timing, 1, 0, 1), DELTA);
        assertEquals(1, timing.warnings().size());
    }
}
