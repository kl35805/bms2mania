package io.github.kl35805.bms2mania.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.Base36;
import io.github.kl35805.bms2mania.bms.BmsParser;

class NoteExtractorTest {

    private static final int ZZ = Base36.parse("ZZ");

    private static NoteExtractor.Result extract(String... lines) {
        return NoteExtractor.extract(BmsParser.parse(String.join("\n", lines)));
    }

    private static Position at(int measure, int index, int size) {
        return new Position(measure, index, size);
    }

    private static List<String> reasons(NoteExtractor.Result result) {
        return result.warnings().stream().map(ChartWarning::reason).toList();
    }

    // ---- 레인 매핑 ----

    @Test
    void mapsKeyChannelsToLanes() {
        NoteExtractor.Result result = extract(
                "#00111:01", "#00112:01", "#00113:01", "#00114:01",
                "#00115:01", "#00118:01", "#00119:01");

        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6),
                result.notes().stream().map(Note::lane).toList());
    }

    @Test
    void dropsScratchAndCountsIt() {
        // 일반 2개 + 롱노트 1개
        NoteExtractor.Result result = extract("#00116:0101", "#00256:0102");

        assertEquals(List.of(), result.notes());
        assertEquals(3, result.droppedScratch());
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void keepsScratchStartsAfterCleanup() {
        // 일반 2개 + 롱노트 1개(시작점만), 롱노트 끝점의 스크래치(마디 2의 1/2)는 빠진다
        NoteExtractor.Result result = extract("#00116:0109", "#00256:0102", "#00216:0003");

        assertEquals(List.of(new Sound(at(1, 0, 1), 1), new Sound(at(1, 1, 2), 9), new Sound(at(2, 0, 1), 1)),
                result.scratch());
    }

    @Test
    void ignoresOtherChannels() {
        // 프리존, 숨김, 지뢰, 2P
        NoteExtractor.Result result = extract("#00117:01", "#00131:01", "#001D1:01", "#00121:01");

        assertEquals(List.of(), result.notes());
        assertEquals(0, result.droppedScratch());
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void sortsNotesByPositionThenLane() {
        NoteExtractor.Result result = extract("#00112:0001", "#00111:0101");

        assertEquals(List.of(
                new Note.Tap(0, at(1, 0, 1), 1),
                new Note.Tap(0, at(1, 1, 2), 1),
                new Note.Tap(1, at(1, 1, 2), 1)), result.notes());
    }

    // ---- 5x 롱노트 ----

    @Test
    void pairsLongChannelInOrder() {
        NoteExtractor.Result result = extract("#00151:02030405");

        assertEquals(List.of(
                new Note.Hold(0, at(1, 0, 1), at(1, 1, 4), 2),
                new Note.Hold(0, at(1, 2, 4), at(1, 3, 4), 4)), result.notes());
    }

    @Test
    void pairsLongChannelAcrossMeasures() {
        NoteExtractor.Result result = extract("#00158:00000002", "#00358:03");

        assertEquals(List.of(new Note.Hold(5, at(1, 3, 4), at(3, 0, 1), 2)), result.notes());
    }

    @Test
    void unpairedLongStartBecomesTap() {
        NoteExtractor.Result result = extract("#00151:020304");

        assertEquals(List.of(
                new Note.Hold(0, at(1, 0, 1), at(1, 1, 3), 2),
                new Note.Tap(0, at(1, 2, 3), 4)), result.notes());
        assertEquals(List.of(new ChartWarning(at(1, 2, 3), "끝점이 없는 롱노트 (일반 노트로 처리)")),
                result.warnings());
    }

    // ---- #LNOBJ ----

    @Test
    void lnObjEndsPreviousNote() {
        NoteExtractor.Result result = extract("#LNOBJ ZZ", "#00111:01ZZ", "#00211:02");

        assertEquals(List.of(
                new Note.Hold(0, at(1, 0, 1), at(1, 1, 2), 1),
                new Note.Tap(0, at(2, 0, 1), 2)), result.notes());
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void lnObjWithoutPreviousNoteBecomesTap() {
        NoteExtractor.Result result = extract("#LNOBJ ZZ", "#00111:ZZ");

        assertEquals(List.of(new Note.Tap(0, at(1, 0, 1), ZZ)), result.notes());
        assertEquals(List.of("시작점이 없는 #LNOBJ 끝점 (일반 노트로 처리)"), reasons(result));
    }

    @Test
    void secondLnObjInARowBecomesTap() {
        NoteExtractor.Result result = extract("#LNOBJ ZZ", "#00111:01ZZZZ00");

        assertEquals(List.of(
                new Note.Hold(0, at(1, 0, 1), at(1, 1, 4), 1),
                new Note.Tap(0, at(1, 2, 4), ZZ)), result.notes());
        assertEquals(1, result.warnings().size());
    }

    @Test
    void lnObjValueIsNormalWithoutHeader() {
        NoteExtractor.Result result = extract("#00111:01ZZ");

        assertEquals(List.of(
                new Note.Tap(0, at(1, 0, 1), 1),
                new Note.Tap(0, at(1, 1, 2), ZZ)), result.notes());
    }

    // ---- 겹침 ----

    @Test
    void laterLineWinsAtSamePosition() {
        NoteExtractor.Result result = extract("#00111:01", "#00111:02");

        assertEquals(List.of(new Note.Tap(0, at(1, 0, 1), 2)), result.notes());
        assertEquals(List.of("같은 위치에 오브젝트가 겹침 (나중 줄 사용)"), reasons(result));
    }

    @Test
    void zeroDoesNotOverwrite() {
        NoteExtractor.Result result = extract("#00111:01", "#00111:00");

        assertEquals(List.of(new Note.Tap(0, at(1, 0, 1), 1)), result.notes());
        assertEquals(List.of(), result.warnings());
    }

    @Test
    void longNoteWinsOverTapAtSamePosition() {
        NoteExtractor.Result result = extract("#00111:01", "#00151:0203");

        assertEquals(List.of(new Note.Hold(0, at(1, 0, 1), at(1, 1, 2), 2)), result.notes());
        assertEquals(List.of("같은 위치에 노트가 겹침 (롱노트 우선)"), reasons(result));
    }

    @Test
    void dropsNotesInsideLongNoteIncludingEnd() {
        // 롱노트 0 ~ 3/4, 노트 1/4(안)과 3/4(끝점), 다음 마디 노트는 남는다
        NoteExtractor.Result result = extract("#00151:02000003", "#00111:00010001", "#00211:01");

        assertEquals(List.of(
                new Note.Hold(0, at(1, 0, 1), at(1, 3, 4), 2),
                new Note.Tap(0, at(2, 0, 1), 1)), result.notes());
        assertEquals(List.of("롱노트 안의 노트 제외", "롱노트 안의 노트 제외"), reasons(result));
    }

    @Test
    void otherLanesAreNotAffected() {
        NoteExtractor.Result result = extract("#00151:0203", "#00112:01");

        assertEquals(2, result.notes().size());
        assertEquals(List.of(), result.warnings());
    }

    // ---- 헤더 ----

    @Test
    void warnsLnType2() {
        NoteExtractor.Result result = extract("#LNTYPE 2", "#00151:0203");

        assertEquals(List.of(new Note.Hold(0, at(1, 0, 1), at(1, 1, 2), 2)), result.notes());
        assertEquals(List.of("#LNTYPE 2 미지원 (1번 방식으로 해석)"), reasons(result));
    }

    @Test
    void tracksLongChannelAndLnObjSeparately() {
        // LR2는 5x 시작점을 앞 노트(0)의 끝점으로 잘못 읽는다. 여기서는 따로 짝짓는다.
        NoteExtractor.Result result = extract("#LNOBJ ZZ", "#00111:01", "#00151:00000203");

        assertEquals(List.of(
                new Note.Tap(0, at(1, 0, 1), 1),
                new Note.Hold(0, at(1, 2, 4), at(1, 3, 4), 2)), result.notes());
        assertEquals(List.of("5x 롱노트와 #LNOBJ를 함께 사용"), reasons(result));
    }

    @Test
    void resultListsAreUnmodifiable() {
        NoteExtractor.Result result = extract("#00111:01");

        assertThrows(UnsupportedOperationException.class, () -> result.notes().clear());
        assertThrows(UnsupportedOperationException.class, () -> result.warnings().clear());
        assertTrue(result.notes().size() == 1);
    }
}
