package io.github.kl35805.bms2mania.osu;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import io.github.kl35805.bms2mania.chart.Chart;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.chart.Note;
import io.github.kl35805.bms2mania.chart.Position;

/**
 * {@link Chart}를 osu!mania 7K용 .osu 텍스트(v14)로 바꾼다.
 * <p>
 * 기준 클라이언트는 osu! stable이다. 빨간선(BPM 변경, STOP 정지·재개, 마디 시작)은
 * {@link TimingPoints}가
 * 소수 ms로 만들고, 노트 시각은 정수 ms 중 그려지는 위치가 정확한 쪽을 쓴다.
 */
public final class OsuWriter {

    /** 합친 음원 파일 이름. */
    public static final String AUDIO_FILENAME = "audio.mp3";
    public static final String CREATOR = "bms2mania";

    private static final String NEWLINE = "\r\n";

    /**
     * 작성 결과.
     *
     * @param text     .osu 파일 내용
     * @param warnings 작성 중 생긴 경고
     */
    public record Result(String text, List<ChartWarning> warnings) {

        public Result {
            warnings = List.copyOf(warnings);
        }
    }

    private OsuWriter() {
    }

    /**
     * {@code chart}를 배경 없이 .osu 텍스트로 쓴다. 줄바꿈은 stable과 같은 CRLF다.
     *
     * @param version 난이도 이름 (예: {@code st12 · dy7}, {@code Unlisted})
     * @param tags    검색 태그 (예: {@code st12 dy7}, 없으면 빈 문자열)
     */
    public static Result write(Chart chart, String version, String tags) {
        return write(chart, version, tags, Optional.empty());
    }

    /**
     * {@code chart}를 .osu 텍스트로 쓴다. 줄바꿈은 stable과 같은 CRLF다.
     *
     * @param version    난이도 이름 (예: {@code st12 · dy7}, {@code Unlisted})
     * @param tags       검색 태그 (예: {@code st12 dy7}, 없으면 빈 문자열)
     * @param background {@code .osz} 안의 배경 이미지 파일 이름 (없으면 빈 값)
     */
    public static Result write(Chart chart, String version, String tags, Optional<String> background) {
        List<String> lines = new ArrayList<>();
        List<ChartWarning> warnings = new ArrayList<>();
        TimingPoints timingPoints = TimingPoints.of(chart.timing(), lastMeasure(chart.notes()));

        lines.add("osu file format v14");
        lines.add("");
        lines.add("[General]");
        lines.add("AudioFilename: " + AUDIO_FILENAME);
        lines.add("AudioLeadIn: 0");
        lines.add("PreviewTime: -1");
        lines.add("Countdown: 0");
        lines.add("SampleSet: Normal");
        lines.add("Mode: 3");
        lines.add("SpecialStyle: 0");
        lines.add("");
        lines.add("[Metadata]");
        lines.add("Title:" + chart.title());
        lines.add("TitleUnicode:" + chart.title());
        lines.add("Artist:" + chart.artist());
        lines.add("ArtistUnicode:" + chart.artist());
        lines.add("Creator:" + CREATOR);
        lines.add("Version:" + version);
        lines.add("Source:");
        lines.add("Tags:" + tags);
        lines.add("BeatmapID:0");
        lines.add("BeatmapSetID:-1");
        lines.add("");
        lines.add("[Difficulty]");
        lines.add("HPDrainRate:7");
        lines.add("CircleSize:7");
        lines.add("OverallDifficulty:8");
        lines.add("ApproachRate:5");
        lines.add("SliderMultiplier:1.4");
        lines.add("SliderTickRate:1");
        lines.add("");
        lines.add("[Events]");
        background.ifPresent(name -> lines.add(backgroundEvent(name)));
        lines.add("");
        lines.add("[TimingPoints]");
        lines.addAll(timingPoints.lines());
        lines.add("");
        lines.add("[HitObjects]");
        for (Note note : chart.notes()) {
            lines.add(hitObject(note, timingPoints, warnings));
        }

        return new Result(String.join(NEWLINE, lines) + NEWLINE, warnings);
    }

    /** 배경 이벤트 한 줄: {@code 0,0,"파일 이름",0,0} (시작 시각 0, 위치 보정 없음). */
    static String backgroundEvent(String name) {
        return "0,0,\"" + name + "\",0,0";
    }

    /** 노트가 있는 마지막 마디 (롱노트는 끝 위치 기준). 노트가 없으면 0. */
    static int lastMeasure(List<Note> notes) {
        int last = 0;
        for (Note note : notes) {
            Position end = note instanceof Note.Hold hold ? hold.end() : note.position();
            last = Math.max(last, end.measure());
        }
        return last;
    }

    /** 노트 한 줄. 정수 ms로 바꾼 롱노트 길이가 0이면 일반 노트로 쓴다. */
    static String hitObject(Note note, TimingPoints timingPoints, List<ChartWarning> warnings) {
        long time = timingPoints.noteTime(note.position());
        String head = laneX(note.lane()) + ",192," + time;
        return switch (note) {
            case Note.Tap tap -> head + ",1,0,0:0:0:0:";
            case Note.Hold hold -> {
                long end = timingPoints.noteTime(hold.end());
                if (end <= time) {
                    warnings.add(new ChartWarning(hold.position(), "길이가 1ms보다 짧은 롱노트 (일반 노트로 처리)"));
                    yield head + ",1,0,0:0:0:0:";
                }
                yield head + ",128,0," + end + ":0:0:0:0:";
            }
        };
    }

    /** 레인 가운데의 x 좌표: {@code floor((레인 + 0.5) × 512 / 7)}. */
    static int laneX(int lane) {
        return (int) ((lane + 0.5) * 512 / Note.LANES);
    }

    /** 지수 표기 없이 쓴 실수. 예: 500.0 → {@code 500}, 1.0E7 → {@code 10000000} */
    static String decimal(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
