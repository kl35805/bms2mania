package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 직접 만든 샘플 BME를 파일 읽기부터 파싱까지 한 번에 확인한다. */
class BmsParserIntegrationTest {

    private static final int ZZ = Base36.parse("ZZ");

    private static BmsFile sample;
    private static BmsChart chart;

    @BeforeAll
    static void parseSample() throws Exception {
        URL resource = BmsParserIntegrationTest.class.getResource("/bms/sample.bme");
        sample = BmsFile.read(Path.of(resource.toURI()));
        chart = BmsParser.parse(sample.text());
    }

    @Test
    void detectsShiftJis() {
        assertEquals(TextEncoding.SHIFT_JIS, sample.encoding());
        assertTrue(sample.encodingDetected());
        assertFalse(sample.hasMalformedText());
    }

    @Test
    void hashMatchesCommittedBytes() {
        assertEquals("f94305160dfabe4348d2bdf186731ea3", sample.hash().md5());
    }

    @Test
    void readsHeaders() {
        assertEquals("テスト曲", chart.title());
        assertEquals("[ANOTHER]", chart.subtitle());
        assertEquals("bms2mania", chart.artist());
        assertEquals(150.0, chart.initialBpm());
        assertEquals(OptionalInt.of(ZZ), chart.lnObj());
    }

    @Test
    void readsDefinitions() {
        assertEquals(4, chart.wavs().size());
        assertEquals("hat closed.wav", chart.wavs().get(4));
        assertEquals(Map.of(1, 300.5), chart.bpms());
        assertEquals(Map.of(1, 96.0), chart.stops());
    }

    @Test
    void readsMeasureLength() {
        assertEquals(0.75, chart.measureLength(1));
        assertEquals(1.0, chart.measureLength(2));
    }

    @Test
    void readsAllEvents() {
        assertEquals(27, chart.events().size());
    }

    @Test
    void readsTimingEvents() {
        assertTrue(chart.events().containsAll(List.of(
                new ChannelEvent(1, "03", 0, 1, 180), // #00103:B4
                new ChannelEvent(2, "08", 2, 4, 1), // #00208:00000100
                new ChannelEvent(2, "09", 1, 2, 1)))); // #00209:0001
    }

    @Test
    void readsLongNoteMarkers() {
        assertTrue(chart.events().containsAll(List.of(
                new ChannelEvent(2, "19", 4, 8, ZZ), // 같은 마디 안에서 끝
                new ChannelEvent(3, "15", 0, 1, 2), // 마디 3에서 시작
                new ChannelEvent(4, "15", 0, 1, ZZ)))); // 마디 4에서 끝
    }

    @Test
    void readsOnlyFirstRandomBranch() {
        assertEquals(List.of(new ChannelEvent(5, "11", 0, 1, 2)),
                chart.events().stream().filter(e -> e.measure() == 5).toList());
        assertEquals(List.of(new RandomSelection(42, "#RANDOM 2", 1)), chart.randomSelections());
    }

    @Test
    void reportsInvalidLineWithLineNumber() {
        assertEquals(1, chart.warnings().size());
        ParseWarning warning = chart.warnings().get(0);
        assertEquals(50, warning.lineNumber());
        assertEquals("#00611:020", warning.line());
    }
}
