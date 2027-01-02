package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BmsParserTest {

    private static BmsChart parse(String... lines) {
        return BmsParser.parse(String.join("\n", lines));
    }

    // ---- 헤더와 정의 ----

    @Test
    void skipsCommentsAndEmptyLines() {
        BmsChart chart = parse("*---------------------- HEADER FIELD", "", "#TITLE A");

        assertEquals(Map.of("TITLE", "A"), chart.headers());
        assertEquals(List.of(), chart.warnings());
    }

    @Test
    void headerNameIsCaseInsensitiveAndLastValueWins() {
        assertEquals("Second", parse("#title First", "#TITLE Second").title());
    }

    @Test
    void headerValueMayContainColon() {
        BmsChart chart = parse("#TITLE Re:Start");

        assertEquals("Re:Start", chart.title());
        assertEquals(List.of(), chart.events());
        assertEquals(List.of(), chart.warnings());
    }

    @Test
    void distinguishesBpmHeaderFromBpmDefinition() {
        BmsChart chart = parse("#BPM 150", "#BPM01 300.5");

        assertEquals(150.0, chart.initialBpm());
        assertEquals(Map.of(1, 300.5), chart.bpms());
    }

    @Test
    void readsWavAndStopDefinitions() {
        BmsChart chart = parse(
                "#WAV0A kick.wav",
                "#WAVU5 SABI FADEIN FX COLOURGLITCH.wav",
                "#STOP01 96");

        assertEquals("kick.wav", chart.wavs().get(Base36.parse("0A")));
        assertEquals("SABI FADEIN FX COLOURGLITCH.wav", chart.wavs().get(Base36.parse("U5")));
        assertEquals(Map.of(1, 96.0), chart.stops());
    }

    // ---- 채널 데이터 ----

    @Test
    void splitsChannelDataIntoEvents() {
        assertEquals(List.of(
                new ChannelEvent(1, "11", 0, 4, 1),
                new ChannelEvent(1, "11", 2, 4, 2)),
                parse("#00111:01000200").events());
    }

    @Test
    void channelIsCaseInsensitive() {
        assertEquals("1A", parse("#0011a:01").events().get(0).channel());
    }

    @Test
    void readsChannel03AsHex() {
        assertEquals(List.of(
                new ChannelEvent(1, "03", 0, 3, 150),
                new ChannelEvent(1, "03", 2, 3, 255)),
                parse("#00103:9600FF").events());
    }

    @Test
    void readsOtherChannelsAsBase36() {
        assertEquals(List.of(new ChannelEvent(1, "09", 0, 1, 35)), parse("#00109:0Z").events());
    }

    // ---- #BASE 62 ----

    @Test
    void base36IgnoresCaseOfIds() {
        BmsChart chart = parse("#WAV0a low.wav", "#WAV0A high.wav", "#00111:0a");

        assertEquals(IdBase.BASE36, chart.idBase());
        assertEquals(Map.of(10, "high.wav"), chart.wavs());
        assertEquals(List.of(new ChannelEvent(1, "11", 0, 1, 10)), chart.events());
    }

    @Test
    void base62DistinguishesCaseOfIds() {
        BmsChart chart = parse("#BASE 62", "#WAV0a low.wav", "#WAV0A high.wav", "#BPMzz 240", "#STOP0b 48",
                "#00111:0a0A", "#00108:zz", "#00109:0b");

        assertEquals(IdBase.BASE62, chart.idBase());
        assertEquals(Map.of(36, "low.wav", 10, "high.wav"), chart.wavs());
        assertEquals(Map.of(3843, 240.0), chart.bpms());
        assertEquals(Map.of(37, 48.0), chart.stops());
        assertEquals(List.of(
                new ChannelEvent(1, "11", 0, 2, 36),
                new ChannelEvent(1, "11", 1, 2, 10),
                new ChannelEvent(1, "08", 0, 1, 3843),
                new ChannelEvent(1, "09", 0, 1, 37)), chart.events());
        assertEquals(List.of(), chart.warnings());
    }

    @Test
    void base62AppliesToDefinitionsBeforeBaseLine() {
        // 정의를 먼저 적고 #BASE 62를 뒤에 둔 채보가 있다
        BmsChart chart = parse("#WAV0a low.wav", "#LNOBJ zz", "#BASE 62", "#00111:0a");

        assertEquals(Map.of(36, "low.wav"), chart.wavs());
        assertEquals(OptionalInt.of(3843), chart.lnObj());
        assertEquals(List.of(new ChannelEvent(1, "11", 0, 1, 36)), chart.events());
    }

    @Test
    void base62KeepsChannel03AsHex() {
        assertEquals(List.of(new ChannelEvent(1, "03", 0, 1, 255)), parse("#BASE 62", "#00103:FF").events());
    }

    @Test
    void ignoresBaseInUnselectedRandomBranch() {
        BmsChart chart = parse("#RANDOM 2", "#IF 2", "#BASE 62", "#ENDIF", "#WAV0a low.wav");

        assertEquals(IdBase.BASE36, chart.idBase());
        assertEquals(Map.of(10, "low.wav"), chart.wavs());
    }

    @Test
    void otherBaseValuesMeanBase36() {
        assertEquals(IdBase.BASE36, parse("#BASE 36").idBase());
        assertEquals(IdBase.BASE36, parse("#BASE 16").idBase());
    }

    @Test
    void base62WarnsInvalidId() {
        BmsChart chart = parse("#BASE 62", "#WAV!! x.wav");

        assertEquals("정의 번호가 62진수 2자리가 아님", chart.warnings().getFirst().reason());
    }

    @Test
    void measureLengthLastValueWins() {
        BmsChart chart = parse("#00102:0.75", "#00102:0.5");

        assertEquals(0.5, chart.measureLength(1));
        assertEquals(List.of(), chart.events());
    }

    @Test
    void keepsEventsInFileOrder() {
        BmsChart chart = parse("#00112:01", "#00111:02", "#00101:03", "#00101:04");

        assertEquals(List.of("12", "11", "01", "01"),
                chart.events().stream().map(ChannelEvent::channel).toList());
    }

    @Test
    void readsOnlyFirstRandomBranchByDefault() {
        BmsChart chart = parse(
                "#RANDOM 2",
                "#IF 1", "#00111:01", "#ENDIF",
                "#IF 2", "#00112:01", "#ENDIF");

        assertEquals(List.of(new ChannelEvent(1, "11", 0, 1, 1)), chart.events());
        assertEquals(List.of(new RandomSelection(1, "#RANDOM 2", 1)), chart.randomSelections());
        assertEquals(Map.of(), chart.headers());
        assertEquals(List.of(), chart.warnings());
    }

    @Test
    void usesGivenRandomStrategy() {
        String text = String.join("\n",
                "#RANDOM 2",
                "#IF 1", "#00111:01", "#ENDIF",
                "#IF 2", "#00112:01", "#ENDIF");

        BmsChart chart = BmsParser.parse(text, max -> 2);

        assertEquals(List.of(new ChannelEvent(1, "12", 0, 1, 1)), chart.events());
    }

    @Test
    void headersInsideRandomBranchAreConditional() {
        BmsChart chart = parse(
                "#RANDOM 2",
                "#IF 1", "#GENRE First", "#ENDIF",
                "#IF 2", "#GENRE Second", "#ENDIF");

        assertEquals("First", chart.header("GENRE").orElseThrow());
    }

    @Test
    void mergesResolverAndParserWarningsInLineOrder() {
        BmsChart chart = parse("#00111:010", "#ENDIF", "#00112:010");

        assertEquals(List.of(1, 2, 3),
                chart.warnings().stream().map(ParseWarning::lineNumber).toList());
    }

    @Test
    void stripsSurroundingWhitespace() {
        assertEquals(List.of(new ChannelEvent(1, "13", 0, 1, 35)), parse("  #00113:0Z  ").events());
    }

    @Test
    void readsCrLfLineEndings() {
        BmsChart chart = BmsParser.parse("#TITLE A\r\n#00111:01\r\n");

        assertEquals("A", chart.title());
        assertEquals(List.of(new ChannelEvent(1, "11", 0, 1, 1)), chart.events());
    }

    // ---- 경고 ----

    @ParameterizedTest
    @ValueSource(strings = {
            "#00111:010", // 데이터 길이가 홀수
            "#00111:", // 데이터가 비어 있음
            "#00202:abc", // 마디 길이가 숫자가 아님
            "#0011:01", // 마디 번호가 3자리가 아님
            "#WAV!! x.wav", // 정의 번호가 36진수가 아님
            "#WAV02", // WAV 파일 이름이 없음
            "#BPM02 abc", // BPM 값이 숫자가 아님
            "#STOP01 -1" // STOP 값이 양수가 아님
    })
    void warnsAndSkipsInvalidLine(String line) {
        BmsChart chart = parse(line);

        assertEquals(1, chart.warnings().size());
        ParseWarning warning = chart.warnings().get(0);
        assertEquals(1, warning.lineNumber());
        assertEquals(line, warning.line());

        assertEquals(List.of(), chart.events());
        assertEquals(Map.of(), chart.headers());
        assertEquals(Map.of(), chart.wavs());
        assertEquals(Map.of(), chart.bpms());
        assertEquals(Map.of(), chart.stops());
        assertEquals(Map.of(), chart.measureLengths());
    }

    @Test
    void invalidPairWarnsButKeepsOtherPairs() {
        BmsChart chart = parse("#00112:01!!02");

        assertEquals(List.of(
                new ChannelEvent(1, "12", 0, 3, 1),
                new ChannelEvent(1, "12", 2, 3, 2)),
                chart.events());
        assertEquals(1, chart.warnings().size());
        assertTrue(chart.warnings().get(0).reason().contains("!!"));
    }

    @Test
    void warningHasLineNumberCountingCommentLines() {
        BmsChart chart = parse("*comment", "#TITLE A", "#00111:010");

        assertEquals(3, chart.warnings().get(0).lineNumber());
    }
}
