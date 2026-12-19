package io.github.kl35805.bms2mania.chart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import io.github.kl35805.bms2mania.bms.BmsChart;

/**
 * 출력 형식과 무관한 채보: 메타데이터, 타이밍, 노트.
 * <p>
 * BMS 해석은 여기서 끝나고, osu 출력은 이 레코드만 보고 만든다.
 *
 * @param title          제목 (부제 포함)
 * @param artist         아티스트
 * @param timing         타이밍 표
 * @param notes          노트 목록 (위치, 레인 순)
 * @param droppedScratch 버린 스크래치 노트 수
 * @param warnings       타이밍과 노트 추출에서 생긴 경고 (위치 순)
 */
public record Chart(String title, String artist, Timing timing, List<Note> notes, int droppedScratch,
        List<ChartWarning> warnings) {

    public Chart {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(artist, "artist");
        Objects.requireNonNull(timing, "timing");
        notes = List.copyOf(notes);
        warnings = List.copyOf(warnings);
    }

    /** {@code bms}의 타이밍을 계산하고 노트를 뽑아 채보를 만든다. */
    public static Chart from(BmsChart bms) {
        Timing timing = TimingEngine.build(bms);
        NoteExtractor.Result extracted = NoteExtractor.extract(bms);

        List<ChartWarning> warnings = new ArrayList<>(timing.warnings());
        warnings.addAll(extracted.warnings());
        warnings.sort(Comparator.comparing(ChartWarning::position));

        return new Chart(fullTitle(bms.title(), bms.subtitle()), bms.artist().strip(), timing,
                extracted.notes(), extracted.droppedScratch(), warnings);
    }

    /**
     * 제목과 부제를 공백으로 잇는다. 부제가 비었거나 제목에 이미 들어 있으면 제목만 쓴다.
     * 예: {@code "Moon" + "[ANOTHER]"} → {@code "Moon [ANOTHER]"}
     */
    public static String fullTitle(String title, String subtitle) {
        String main = title.strip();
        String sub = subtitle.strip();
        if (sub.isEmpty() || main.contains(sub)) {
            return main;
        }
        return main + " " + sub;
    }
}
