package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RandomResolverTest {

    private static RandomResolver.Result resolve(RandomStrategy strategy, String... lines) {
        return RandomResolver.resolve(List.of(lines), strategy);
    }

    private static RandomResolver.Result resolve(String... lines) {
        return resolve(RandomStrategy.FIRST, lines);
    }

    /** 남은 줄의 내용만 꺼낸다. */
    private static List<String> kept(RandomResolver.Result result) {
        return result.lines().stream().map(RandomResolver.Line::text).toList();
    }

    // ---- 기본 동작 ----

    @Test
    void keepsLinesOutsideRandom() {
        RandomResolver.Result result = resolve("*comment", "#TITLE A");

        assertEquals(List.of("*comment", "#TITLE A"), kept(result));
        assertEquals(List.of(), result.selections());
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void choosesFirstBranchByDefault() {
        RandomResolver.Result result = resolve(
                "#RANDOM 2",
                "#IF 1", "A", "#ENDIF",
                "#IF 2", "B", "#ENDIF");

        assertEquals(List.of("A"), kept(result));
        assertEquals(List.of(new RandomSelection(1, "#RANDOM 2", 1)), result.selections());
    }

    @Test
    void usesGivenStrategy() {
        RandomResolver.Result result = resolve(max -> 2,
                "#RANDOM 2",
                "#IF 1", "A", "#ENDIF",
                "#IF 2", "B", "#ENDIF");

        assertEquals(List.of("B"), kept(result));
    }

    @Test
    void controlCommandsAreCaseInsensitive() {
        assertEquals(List.of("A"), kept(resolve("#random 2", "#if 1", "A", "#endif")));
    }

    @Test
    void keepsOriginalLineNumbers() {
        RandomResolver.Result result = resolve("#RANDOM 2", "#IF 2", "B", "#ENDIF", "#IF 1", "A", "#ENDIF");

        assertEquals(List.of(new RandomResolver.Line(6, "A")), result.lines());
    }

    @Test
    void readsLinesAfterEndIfWithoutEndRandom() {
        // paraoka - L9의 U9 차분처럼 #ENDRANDOM 없이 일반 줄이 이어지는 경우
        RandomResolver.Result result = resolve(
                "#RANDOM 2",
                "#IF 1", "A", "#ENDIF",
                "#IF 2", "B", "#ENDIF",
                "C");

        assertEquals(List.of("A", "C"), kept(result));
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void consecutiveRandomsWithoutEndRandomChooseEachValue() {
        // 薄雲 [六角形的+]처럼 #ENDRANDOM 없이 #RANDOM 블록이 파일 끝까지 이어지는 경우
        RandomResolver.Result result = resolve(max -> max,
                "#RANDOM 2",
                "#IF 1", "A", "#ENDIF",
                "#IF 2", "B", "#ENDIF",
                "#RANDOM 3",
                "#IF 1", "C", "#ENDIF",
                "#IF 3", "D", "#ENDIF");

        assertEquals(List.of("B", "D"), kept(result));
        assertEquals(List.of(new RandomSelection(1, "#RANDOM 2", 2), new RandomSelection(8, "#RANDOM 3", 3)),
                result.selections());
        assertEquals(List.of(), result.warnings());
    }

    // ---- #ELSEIF, #ELSE, #SETRANDOM ----

    @ParameterizedTest
    @CsvSource({ "1, A", "2, B", "3, C" })
    void elseIfAndElseChooseOneBranch(int chosen, String expected) {
        RandomResolver.Result result = resolve(max -> chosen,
                "#RANDOM 3",
                "#IF 1", "A",
                "#ELSEIF 2", "B",
                "#ELSE", "C",
                "#ENDIF");

        assertEquals(List.of(expected), kept(result));
    }

    @Test
    void firstMatchingBranchWins() {
        assertEquals(List.of("A"), kept(resolve("#RANDOM 1", "#IF 1", "A", "#ELSEIF 1", "B", "#ENDIF")));
    }

    @Test
    void setRandomUsesFixedValueWithoutStrategy() {
        RandomStrategy mustNotBeCalled = max -> {
            throw new AssertionError("strategy must not be called");
        };

        RandomResolver.Result result = resolve(mustNotBeCalled,
                "#SETRANDOM 2",
                "#IF 1", "A", "#ENDIF",
                "#IF 2", "B", "#ENDIF");

        assertEquals(List.of("B"), kept(result));
        assertEquals(List.of(new RandomSelection(1, "#SETRANDOM 2", 2)), result.selections());
    }

    // ---- 중첩 ----

    private static final String[] NESTED = {
            "#RANDOM 2",
            "#IF 1",
            "#RANDOM 2",
            "#IF 1", "A", "#ENDIF",
            "#IF 2", "B", "#ENDIF",
            "#ENDRANDOM",
            "#ENDIF",
            "#IF 2", "C", "#ENDIF",
            "#ENDRANDOM",
            "D" };

    @Test
    void nestedRandomInsideChosenBranch() {
        RandomResolver.Result result = resolve(NESTED);

        assertEquals(List.of("A", "D"), kept(result));
        assertEquals(2, result.selections().size());
    }

    @Test
    void nestedRandomInsideSkippedBranchIsNotRecorded() {
        RandomResolver.Result result = resolve(max -> 2, NESTED);

        assertEquals(List.of("C", "D"), kept(result));
        assertEquals(List.of(new RandomSelection(1, "#RANDOM 2", 2)), result.selections());
    }

    // ---- 경고 ----

    @Test
    void ifOutsideRandomIsSkippedWithWarning() {
        RandomResolver.Result result = resolve("#IF 1", "A", "#ENDIF", "B");

        assertEquals(List.of("B"), kept(result));
        assertEquals(1, result.warnings().size());
        assertEquals(1, result.warnings().get(0).lineNumber());
    }

    @ParameterizedTest
    @ValueSource(strings = { "#RANDOM abc", "#RANDOM 0" })
    void invalidRangeWarnsAndUsesOne(String randomLine) {
        RandomResolver.Result result = resolve(randomLine, "#IF 1", "A", "#ENDIF");

        assertEquals(List.of("A"), kept(result));
        assertEquals(1, result.selections().get(0).value());
        assertEquals(1, result.warnings().size());
    }

    @Test
    void unclosedIfWarnsAtEndOfFile() {
        RandomResolver.Result result = resolve("#RANDOM 2", "#IF 1", "A");

        assertEquals(List.of("A"), kept(result));
        assertEquals(1, result.warnings().size());
        assertEquals(2, result.warnings().get(0).lineNumber());
    }

    @ParameterizedTest
    @ValueSource(strings = { "#ENDIF", "#ELSE", "#ELSEIF 1", "#ENDRANDOM" })
    void strayControlLineWarns(String line) {
        RandomResolver.Result result = resolve(line);

        assertEquals(List.of(), kept(result));
        assertEquals(1, result.warnings().size());
        assertEquals(line, result.warnings().get(0).line());
    }

    @Test
    void secondElseWarnsAndIsSkipped() {
        RandomResolver.Result result = resolve(
                "#RANDOM 2", "#IF 2", "A", "#ELSE", "B", "#ELSE", "C", "#ENDIF");

        assertEquals(List.of("B"), kept(result));
        assertEquals(1, result.warnings().size());
    }

    @Test
    void unsupportedSwitchWarnsAndIsDropped() {
        RandomResolver.Result result = resolve("#SWITCH 2", "A");

        assertEquals(List.of("A"), kept(result));
        assertEquals(1, result.warnings().size());
    }

    @Test
    void rejectsStrategyOutOfRange() {
        assertThrows(IllegalStateException.class, () -> resolve(max -> 0, "#RANDOM 2"));
    }
}
