package io.github.kl35805.bms2mania.osu;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import io.github.kl35805.bms2mania.chart.Chart;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.chart.Note;
import io.github.kl35805.bms2mania.chart.Timing;

/**
 * {@link Chart}를 osu!mania 7K용 .osu 텍스트(v14)로 바꾼다.
 * <p>
 * 기준 클라이언트는 osu! stable이다. 시간은 모두 정수 ms로 반올림한다.
 * BPM 변경은 빨간선(uninherited timing point)으로 쓰고, STOP은 노트 시간에만 반영한다.
 */
public final class OsuWriter {

    /** 합친 음원 파일 이름. */
    public static final String AUDIO_FILENAME = "audio.mp3";
    /** 난이도표 레벨이 없을 때의 난이도 이름. */
    public static final String UNLISTED = "Unlisted";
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

    /** {@code chart}를 .osu 텍스트로 쓴다. 줄바꿈은 stable과 같은 CRLF다. */
    public static Result write(Chart chart) {
        List<String> lines = new ArrayList<>();
        List<ChartWarning> warnings = new ArrayList<>();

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
        lines.add("Version:" + UNLISTED);
        lines.add("Source:");
        lines.add("Tags:");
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
        lines.add("");
        lines.add("[TimingPoints]");
        lines.addAll(timingPoints(chart.timing()));
        lines.add("");
        lines.add("[HitObjects]");
        for (Note note : chart.notes()) {
            lines.add(hitObject(note, chart.timing(), warnings));
        }

        return new Result(String.join(NEWLINE, lines) + NEWLINE, warnings);
    }

    /** 빨간선 목록. 반올림한 시각이 같으면 마지막 BPM만 남긴다. */
    static List<String> timingPoints(Timing timing) {
        List<String> lines = new ArrayList<>();
        long lastTime = Long.MIN_VALUE;
        for (Timing.BpmChange change : timing.bpmChanges()) {
            long time = Math.round(change.millis());
            String line = time + "," + decimal(60000 / change.bpm()) + ",4,1,0,100,1,0";
            if (time == lastTime) {
                lines.set(lines.size() - 1, line);
            } else {
                lines.add(line);
            }
            lastTime = time;
        }
        return lines;
    }

    /** 노트 한 줄. 반올림한 롱노트 길이가 0이면 일반 노트로 쓴다. */
    static String hitObject(Note note, Timing timing, List<ChartWarning> warnings) {
        long time = Math.round(timing.millisAt(note.position()));
        String head = laneX(note.lane()) + ",192," + time;
        return switch (note) {
            case Note.Tap tap -> head + ",1,0,0:0:0:0:";
            case Note.Hold hold -> {
                long end = Math.round(timing.millisAt(hold.end()));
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
