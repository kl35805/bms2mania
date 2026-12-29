package io.github.kl35805.bms2mania.chart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.ChannelEvent;

/**
 * 출력 형식과 무관한 채보: 메타데이터, 타이밍, 노트, 노트가 아닌 소리.
 * <p>
 * BMS 해석은 여기서 끝나고, osu 출력과 음원 만들기는 이 레코드만 보고 만든다.
 *
 * @param title    제목 (부제 포함)
 * @param artist   아티스트
 * @param timing   타이밍 표
 * @param notes    노트 목록 (위치, 레인 순)
 * @param bgm      BGM 채널(01)의 소리 (위치 순, 같은 위치는 파일 순서)
 * @param scratch  버린 스크래치 노트 (위치 순). 노트로는 쓰지 않고 키음만 쓴다.
 * @param warnings 타이밍과 노트 추출에서 생긴 경고 (위치 순)
 */
public record Chart(String title, String artist, Timing timing, List<Note> notes, List<Sound> bgm,
        List<Sound> scratch, List<ChartWarning> warnings) {

    /** BGM 채널. */
    private static final String BGM_CHANNEL = "01";

    public Chart {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(artist, "artist");
        Objects.requireNonNull(timing, "timing");
        notes = List.copyOf(notes);
        bgm = List.copyOf(bgm);
        scratch = List.copyOf(scratch);
        warnings = List.copyOf(warnings);
    }

    /** 버린 스크래치 노트 수 (롱노트는 1개로 센다). */
    public int droppedScratch() {
        return scratch.size();
    }

    /** {@code bms}의 타이밍을 계산하고 노트를 뽑아 채보를 만든다. */
    public static Chart from(BmsChart bms) {
        Timing timing = TimingEngine.build(bms);
        NoteExtractor.Result extracted = NoteExtractor.extract(bms);

        List<ChartWarning> warnings = new ArrayList<>(timing.warnings());
        warnings.addAll(extracted.warnings());
        warnings.sort(Comparator.comparing(ChartWarning::position));

        return new Chart(fullTitle(bms.title(), bms.subtitle()), bms.artist().strip(), timing,
                extracted.notes(), bgm(bms), extracted.scratch(), warnings);
    }

    /** BGM 채널(01)의 오브젝트. 같은 위치에 여러 개가 있으면 모두 소리를 낸다. */
    private static List<Sound> bgm(BmsChart bms) {
        List<Sound> bgm = new ArrayList<>();
        for (ChannelEvent event : bms.events()) {
            if (event.channel().equals(BGM_CHANNEL)) {
                bgm.add(new Sound(Position.of(event), event.value()));
            }
        }
        bgm.sort(Comparator.comparing(Sound::position)); // 안정 정렬이라 같은 위치는 파일 순서
        return bgm;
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
