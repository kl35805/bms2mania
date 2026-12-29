package io.github.kl35805.bms2mania.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.BmsParser;

class ChartTest {

    private static Chart chart(String... lines) {
        return Chart.from(BmsParser.parse(String.join("\n", lines)));
    }

    @Test
    void joinsTitleAndSubtitle() {
        assertEquals("Moon [ANOTHER]", Chart.fullTitle("Moon", "[ANOTHER]"));
        assertEquals("Moon [ANOTHER]", Chart.fullTitle(" Moon ", " [ANOTHER] "));
    }

    @Test
    void skipsSubtitleAlreadyInTitle() {
        assertEquals("Moon [ANOTHER]", Chart.fullTitle("Moon [ANOTHER]", "[ANOTHER]"));
    }

    @Test
    void skipsEmptySubtitle() {
        assertEquals("Moon", Chart.fullTitle("Moon", ""));
        assertEquals("Moon", Chart.fullTitle("Moon", "  "));
    }

    @Test
    void buildsFromBmsChart() {
        Chart chart = chart("#TITLE Moon", "#SUBTITLE [ANOTHER]", "#ARTIST A", "#BPM 120",
                "#00111:01", "#00116:01");

        assertEquals("Moon [ANOTHER]", chart.title());
        assertEquals("A", chart.artist());
        assertEquals(List.of(new Note.Tap(0, Position.start(1), 1)), chart.notes());
        assertEquals(1, chart.droppedScratch());
        assertEquals(2000, chart.timing().millisAt(Position.start(1)), 1e-9);
    }

    @Test
    void collectsBgmInPositionOrder() {
        Chart chart = chart("#00201:02", "#00101:0100", "#00101:03", "#00111:04");

        // 같은 위치는 파일 순서, 노트(04)는 BGM이 아니다
        assertEquals(List.of(new Sound(Position.start(1), 1), new Sound(Position.start(1), 3),
                new Sound(Position.start(2), 2)), chart.bgm());
    }

    @Test
    void keepsDroppedScratchForSounds() {
        Chart chart = chart("#00116:05", "#00256:0607");

        assertEquals(List.of(new Sound(Position.start(1), 5), new Sound(Position.start(2), 6)), chart.scratch());
        assertEquals(2, chart.droppedScratch());
    }

    @Test
    void missingTitleAndArtistAreEmpty() {
        Chart chart = chart("#00111:01");

        assertEquals("", chart.title());
        assertEquals("", chart.artist());
    }

    @Test
    void mergesWarningsByPosition() {
        // 마디 2: 정의되지 않은 STOP (타이밍), 마디 1: 끝점 없는 롱노트 (노트 추출)
        Chart chart = chart("#00209:01", "#00151:01");

        assertEquals(List.of(
                new ChartWarning(Position.start(1), "끝점이 없는 롱노트 (일반 노트로 처리)"),
                new ChartWarning(Position.start(2), "정의되지 않은 STOP 01")), chart.warnings());
    }

    @Test
    void listsAreUnmodifiable() {
        Chart chart = chart("#00111:01");

        assertThrows(UnsupportedOperationException.class, () -> chart.notes().clear());
        assertThrows(UnsupportedOperationException.class, () -> chart.warnings().clear());
    }
}
