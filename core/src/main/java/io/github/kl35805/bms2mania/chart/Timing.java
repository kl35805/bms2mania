package io.github.kl35805.bms2mania.chart;

import java.util.List;
import java.util.Objects;

/**
 * 채보의 위치를 시간(ms)으로 바꾸는 표. {@link TimingEngine}이 만든다.
 * <p>
 * 시간은 곡 시작(마디 000의 시작)을 0ms로 한다. STOP과 같은 위치에 있는 노트는
 * 정지가 시작되는 시각으로 계산한다.
 */
public final class Timing {

    /** 박자를 바꾼 지점. 시작 BPM도 마디 000 시작에 하나로 들어 있다. */
    public record BpmChange(Position position, double millis, double bpm) {
    }

    /** 정지 구간. {@code millis}부터 {@code durationMillis} 동안 멈춘다. */
    public record Stop(Position position, double millis, double durationMillis) {
    }

    /** 위치 계산의 기준점: BPM 변경이나 STOP을 반영한 직후의 상태. */
    record Anchor(Position position, double beat, double millisAfter, double bpmAfter) {
    }

    private final double[] measureStartBeats;
    private final double[] measureBeats;
    private final double initialBpm;
    private final List<Anchor> anchors;
    private final List<BpmChange> bpmChanges;
    private final List<Stop> stops;
    private final List<ChartWarning> warnings;

    Timing(double[] measureStartBeats, double[] measureBeats, double initialBpm, List<Anchor> anchors,
            List<BpmChange> bpmChanges, List<Stop> stops, List<ChartWarning> warnings) {
        this.measureStartBeats = measureStartBeats.clone();
        this.measureBeats = measureBeats.clone();
        this.initialBpm = initialBpm;
        this.anchors = List.copyOf(anchors);
        this.bpmChanges = List.copyOf(bpmChanges);
        this.stops = List.copyOf(stops);
        this.warnings = List.copyOf(warnings);
    }

    /** 곡 시작부터 센 박 수. 한 박은 4/4 박자의 4분음표다. */
    public double beatAt(Position position) {
        int measure = position.measure();
        return measureStartBeats[measure] + position.fraction() * measureBeats[measure];
    }

    /** 마디의 길이(박). 4/4 박자 마디는 4박이고, ch02 배율이 있으면 4박 × 배율이다. */
    public double measureBeats(int measure) {
        return measureBeats[measure];
    }

    /** 위치의 시각(ms). 같은 위치의 STOP은 아직 반영하지 않은 시각이다. */
    public double millisAt(Position position) {
        Objects.requireNonNull(position, "position");
        Anchor anchor = lastAnchorBefore(position);
        double beat = beatAt(position);
        if (anchor == null) {
            return beat * 60000 / initialBpm;
        }
        return anchor.millisAfter() + (beat - anchor.beat()) * 60000 / anchor.bpmAfter();
    }

    /** BPM 변경 목록 (시간 순, 시작 BPM 포함). */
    public List<BpmChange> bpmChanges() {
        return bpmChanges;
    }

    /** STOP 목록 (시간 순). */
    public List<Stop> stops() {
        return stops;
    }

    /** 타이밍 계산 중 생긴 경고. */
    public List<ChartWarning> warnings() {
        return warnings;
    }

    /** {@code position}보다 앞에 있는 마지막 기준점. 같은 위치는 포함하지 않는다. */
    private Anchor lastAnchorBefore(Position position) {
        int low = 0;
        int high = anchors.size() - 1;
        Anchor found = null;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            Anchor anchor = anchors.get(middle);
            if (anchor.position().compareTo(position) < 0) {
                found = anchor;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found;
    }
}
