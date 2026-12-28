package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.chart.Chart;

class SoundEventTest {

    private static List<SoundEvent> events(String... lines) {
        return SoundEvent.of(Chart.from(BmsParser.parse(String.join("\n", lines))));
    }

    private static SoundEvent at(long frame, int wav) {
        return new SoundEvent(frame, wav);
    }

    @Test
    void convertsTimeToFrames() {
        // BPM 120: 마디 1 시작 = 2000ms = 88200프레임
        assertEquals(List.of(at(88_200, 1)), events("#BPM 120", "#00111:01"));
    }

    @Test
    void doesNotRoundToWholeMilliseconds() {
        // BPM 130, 마디 0의 1/3 = 615.38…ms → 27138.46프레임. 615ms로 자르면 27121
        assertEquals(List.of(at(27_138, 1)), events("#BPM 130", "#00011:000100"));
    }

    @Test
    void collectsBgmNotesLongNoteStartsAndScratch() {
        // 마디 1 시작(BPM 130) = 1846.15…ms = 81415프레임. 롱노트 끝(07)은 소리가 없다
        assertEquals(List.of(at(81_415, 5), at(81_415, 6), at(81_415, 8)),
                events("#00101:05", "#00151:0607", "#00116:08"));
    }

    @Test
    void lnObjEndMakesNoSound() {
        assertEquals(List.of(at(81_415, 1)), events("#LNOBJ ZZ", "#00111:01ZZ"));
    }

    @Test
    void noteAtStopPlaysBeforeTheStop() {
        // BPM 120, 마디 1 시작에 1마디(2000ms) STOP: 시작 노트는 2000ms, 반 마디 뒤 노트는 5000ms
        assertEquals(List.of(at(88_200, 2), at(220_500, 3)),
                events("#BPM 120", "#STOP01 192", "#00109:01", "#00111:0203"));
    }

    @Test
    void notesRemovedByCleanupMakeNoSound() {
        // 롱노트 끝점 위치의 노트(03)는 노트 추출에서 빠진다
        assertEquals(List.of(at(81_415, 1)), events("#00151:0101", "#00111:0003"));
    }

    @Test
    void sameSoundAtSameFrameOnce() {
        assertEquals(List.of(at(81_415, 1), at(81_415, 2)),
                events("#00101:01", "#00101:01", "#00111:01", "#00101:02"));
    }

    @Test
    void rejectsNegativeFrame() {
        assertThrows(IllegalArgumentException.class, () -> new SoundEvent(-1, 1));
    }
}
