package io.github.kl35805.bms2mania.osu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;

class LaneSpacingTest {

    private static LaneSpacing.Placed tap(int lane, long time) {
        return new LaneSpacing.Placed(lane, time, time, false);
    }

    private static LaneSpacing.Placed hold(int lane, long time, long end) {
        return new LaneSpacing.Placed(lane, time, end, true);
    }

    private static void assertResult(List<LaneSpacing.Placed> notes, int shifted, int dropped, long maxShift,
            LaneSpacing.Result result) {
        assertEquals(notes, result.notes());
        assertEquals(shifted, result.shifted());
        assertEquals(dropped, result.dropped());
        assertEquals(maxShift, result.maxShift());
    }

    // ---- 고칠 곳이 없으면 그대로 ----

    @Test
    void keepsListAsIsWhenNothingToFix() {
        // 시각 순서가 아닌 목록도 순서를 바꾸지 않는다
        List<LaneSpacing.Placed> notes = List.of(tap(1, 10), tap(0, 5), tap(0, 7), hold(2, 0, 100), tap(2, 100));

        LaneSpacing.Result result = LaneSpacing.apply(notes);

        assertSame(notes, result.notes());
        assertResult(notes, 0, 0, 0, result);
    }

    @Test
    void keepsTwoMillisecondGap() {
        List<LaneSpacing.Placed> notes = List.of(tap(0, 100), tap(0, 102), tap(0, 104));

        assertResult(notes, 0, 0, 0, LaneSpacing.apply(notes));
    }

    @Test
    void keepsSameTimeInOtherLanes() {
        List<LaneSpacing.Placed> notes = List.of(tap(0, 100), tap(1, 100), tap(6, 100));

        assertResult(notes, 0, 0, 0, LaneSpacing.apply(notes));
    }

    @Test
    void keepsEmptyList() {
        assertResult(List.of(), 0, 0, 0, LaneSpacing.apply(List.of()));
    }

    // ---- 밀기 ----

    @Test
    void shiftsSameTimeNote() {
        LaneSpacing.Result result = LaneSpacing.apply(List.of(tap(0, 100), tap(0, 100)));

        assertResult(List.of(tap(0, 100), tap(0, 102)), 1, 0, 2, result);
    }

    @Test
    void shiftsOneMillisecondGap() {
        LaneSpacing.Result result = LaneSpacing.apply(List.of(tap(0, 100), tap(0, 101)));

        assertResult(List.of(tap(0, 100), tap(0, 102)), 1, 0, 1, result);
    }

    @Test
    void shiftsStackOfSeven() {
        LaneSpacing.Result result = LaneSpacing.apply(List.of(tap(3, 100), tap(3, 100), tap(3, 100), tap(3, 100),
                tap(3, 100), tap(3, 100), tap(3, 100)));

        assertResult(List.of(tap(3, 100), tap(3, 102), tap(3, 104), tap(3, 106), tap(3, 108), tap(3, 110),
                tap(3, 112)), 6, 0, 12, result);
    }

    @Test
    void shiftsHoldWithItsEnd() {
        LaneSpacing.Result result = LaneSpacing.apply(List.of(tap(0, 100), hold(0, 101, 201)));

        assertResult(List.of(tap(0, 100), hold(0, 102, 202)), 1, 0, 1, result);
    }

    @Test
    void allowsNoteAtHoldEnd() {
        List<LaneSpacing.Placed> notes = List.of(hold(0, 100, 200), tap(0, 200), hold(0, 202, 300), hold(0, 300, 400));

        assertResult(notes, 0, 0, 0, LaneSpacing.apply(notes));
    }

    @Test
    void shiftsNoteInsideHoldToHoldEnd() {
        LaneSpacing.Result result = LaneSpacing.apply(List.of(hold(0, 100, 200), tap(0, 199)));

        assertResult(List.of(hold(0, 100, 200), tap(0, 200)), 1, 0, 1, result);
    }

    @Test
    void reordersByTimeAfterShift() {
        LaneSpacing.Result result = LaneSpacing.apply(List.of(tap(0, 100), tap(0, 100), tap(1, 101)));

        assertResult(List.of(tap(0, 100), tap(1, 101), tap(0, 102)), 1, 0, 2, result);
    }

    // ---- 버리기 ----

    @Test
    void dropsNoteThatNeedsMoreThanMaxShift() {
        // 같은 ms 10개: 9번째까지 0~16ms 밀고, 10번째는 18ms를 밀어야 해서 버린다
        LaneSpacing.Result result = LaneSpacing.apply(List.of(tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100),
                tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100)));

        assertResult(List.of(tap(0, 100), tap(0, 102), tap(0, 104), tap(0, 106), tap(0, 108), tap(0, 110),
                tap(0, 112), tap(0, 114), tap(0, 116)), 8, 1, 16, result);
    }

    @Test
    void comparesWithLastKeptNoteAfterDrop() {
        // 117ms 노트는 버린 노트가 아니라 116ms로 민 노트와 비교한다 → 118ms
        LaneSpacing.Result result = LaneSpacing.apply(List.of(tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100),
                tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 100), tap(0, 117)));

        assertEquals(tap(0, 118), result.notes().getLast());
        assertEquals(9, result.shifted());
        assertEquals(1, result.dropped());
    }
}
