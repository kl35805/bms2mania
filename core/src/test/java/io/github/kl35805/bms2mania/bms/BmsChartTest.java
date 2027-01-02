package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class BmsChartTest {

    private static BmsChart withHeaders(Map<String, String> headers) {
        return new BmsChart(headers, Map.of(), Map.of(), Map.of(), Map.of(), List.of(), List.of(), List.of(),
                IdBase.BASE36);
    }

    @Test
    void emptyChartUsesDefaults() {
        BmsChart chart = withHeaders(Map.of());

        assertEquals("", chart.title());
        assertEquals("", chart.subtitle());
        assertEquals("", chart.artist());
        assertEquals(BmsChart.DEFAULT_BPM, chart.initialBpm());
        assertEquals(BmsChart.DEFAULT_LN_TYPE, chart.lnType());
        assertTrue(chart.lnObj().isEmpty());
        assertEquals(BmsChart.DEFAULT_MEASURE_LENGTH, chart.measureLength(1));
        assertEquals(List.of(), chart.randomSelections());
    }

    @Test
    void readsBasicHeaders() {
        BmsChart chart = withHeaders(Map.of(
                "TITLE", "BIG LOVE",
                "SUBTITLE", "[HEARTFUL]",
                "ARTIST", "Alkome"));

        assertEquals("BIG LOVE", chart.title());
        assertEquals("[HEARTFUL]", chart.subtitle());
        assertEquals("Alkome", chart.artist());
    }

    @Test
    void headerLookupIsCaseInsensitive() {
        BmsChart chart = withHeaders(Map.of("TITLE", "BIG LOVE"));

        assertEquals("BIG LOVE", chart.header("title").orElseThrow());
    }

    @ParameterizedTest
    @CsvSource({ "175, 175.0", "' 150.5 ', 150.5" })
    void parsesInitialBpm(String text, double expected) {
        assertEquals(expected, withHeaders(Map.of("BPM", text)).initialBpm());
    }

    @ParameterizedTest
    @ValueSource(strings = { "abc", "0", "-120", "NaN", "Infinity" })
    void invalidBpmFallsBackToDefault(String text) {
        assertEquals(BmsChart.DEFAULT_BPM, withHeaders(Map.of("BPM", text)).initialBpm());
    }

    @ParameterizedTest
    @ValueSource(strings = { "ZY", "zy" })
    void readsLnObj(String text) {
        assertEquals(OptionalInt.of(Base36.parse("ZY")), withHeaders(Map.of("LNOBJ", text)).lnObj());
    }

    @ParameterizedTest
    @ValueSource(strings = { "Z", "ZZZ", "!!" })
    void invalidLnObjIsEmpty(String text) {
        assertTrue(withHeaders(Map.of("LNOBJ", text)).lnObj().isEmpty());
    }

    @Test
    void readsLnType() {
        assertEquals(2, withHeaders(Map.of("LNTYPE", "2")).lnType());
    }

    @Test
    void invalidLnTypeFallsBackToDefault() {
        assertEquals(BmsChart.DEFAULT_LN_TYPE, withHeaders(Map.of("LNTYPE", "x")).lnType());
    }

    @Test
    void measureLengthUsesChannel02OrDefault() {
        BmsChart chart = new BmsChart(Map.of(), Map.of(), Map.of(), Map.of(),
                Map.of(3, 0.75), List.of(), List.of(), List.of(), IdBase.BASE36);

        assertEquals(0.75, chart.measureLength(3));
        assertEquals(BmsChart.DEFAULT_MEASURE_LENGTH, chart.measureLength(4));
    }

    @Test
    void lnObjUsesIdBase() {
        BmsChart chart = new BmsChart(Map.of("LNOBJ", "zz"), Map.of(), Map.of(), Map.of(), Map.of(), List.of(),
                List.of(), List.of(), IdBase.BASE62);

        assertEquals(OptionalInt.of(3843), chart.lnObj());
    }

    @Test
    void rejectsLowercaseHeaderKey() {
        assertThrows(IllegalArgumentException.class, () -> withHeaders(Map.of("title", "x")));
    }

    @Test
    void rejectsNullValue() {
        Map<String, String> headers = new HashMap<>();
        headers.put("TITLE", null);

        assertThrows(NullPointerException.class, () -> withHeaders(headers));
    }

    @Test
    void copiesCollectionsDefensively() {
        List<ChannelEvent> events = new ArrayList<>();
        events.add(new ChannelEvent(1, "11", 0, 1, 1));
        BmsChart chart = new BmsChart(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), events, List.of(), List.of(),
                IdBase.BASE36);

        events.clear();

        assertEquals(1, chart.events().size());
    }

    @Test
    void collectionsAreUnmodifiable() {
        BmsChart chart = withHeaders(new HashMap<>(Map.of("TITLE", "x")));

        assertThrows(UnsupportedOperationException.class, () -> chart.headers().put("ARTIST", "y"));
        assertThrows(UnsupportedOperationException.class,
                () -> chart.events().add(new ChannelEvent(1, "11", 0, 1, 1)));
    }
}
