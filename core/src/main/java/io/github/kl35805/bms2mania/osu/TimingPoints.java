package io.github.kl35805.bms2mania.osu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import io.github.kl35805.bms2mania.chart.Position;
import io.github.kl35805.bms2mania.chart.Timing;

/**
 * {@link Timing}을 osu!의 빨간선(uninherited timing point) 목록으로 바꾼다.
 * <ul>
 * <li>BPM 변경: 그 BPM의 빨간선</li>
 * <li>STOP: 시작에 거의 멈춘 빨간선(beatLength {@value #STOP_BEAT_LENGTH}), 끝에 직전 BPM으로
 * 재개하는 빨간선</li>
 * <li>마디: 모든 마디 시작에 빨간선. meter는 마디 길이(박)의 올림이라, 4/4가 아닌 마디 안에 마디선이 더 생기지
 * 않는다.</li>
 * <li>마디 중간의 빨간선과 재개 빨간선은 첫 마디선을 생략(effects 8)한다.</li>
 * </ul>
 * 시각은 반올림하지 않은 소수 ms로 쓴다. 아주 짧은 고속 구간(워프)도 사라지지 않는다.
 * 같은 위치에서는 마디 → BPM → 정지 → 재개 순서로 놓고, 시각이 같은 빨간선이 여럿이면 마지막 것만 남긴다.
 * <p>
 * 노트 시각은 정수 ms라서 반올림하면 순간 이동 직전에 떨어져 다른 위치에 그려질 수 있다.
 * {@link #noteTime(Position)}은 내림과 올림 중 그려지는 위치가 더 정확한 쪽을 고른다.
 * <p>
 * 샘플은 Normal 세트의 커스텀 1번({@code ,1,1,})이다. 0번(기본)이면 osu!가
 * 스킨 소리를 내므로, 맵 폴더의 무음 샘플({@link Hitsounds})이 쓰이도록 1번으로 둔다.
 */
final class TimingPoints {

    /** 정지 구간 빨간선의 beatLength(ms). 이 동안 화면이 사실상 멈춘다. */
    static final double STOP_BEAT_LENGTH = 999999999;

    private static final int MEASURE = 0;
    private static final int BPM = 1;
    private static final int STOP = 2;
    private static final int RESUME = 3;

    /**
     * 빨간선 하나.
     *
     * @param time             시각(ms)
     * @param beat             이 빨간선 위치의 박
     * @param beatLength       한 박의 길이(ms)
     * @param meter            마디선 간격(박)
     * @param omitFirstBarline 이 빨간선 위치의 마디선을 생략하면 true
     */
    record Point(double time, double beat, double beatLength, int meter, boolean omitFirstBarline) {

        /** .osu의 빨간선 한 줄. */
        String line() {
            return OsuWriter.decimal(time) + "," + OsuWriter.decimal(beatLength) + "," + meter + ",1,1,100,1,"
                    + (omitFirstBarline ? 8 : 0);
        }
    }

    /** 빨간선을 만들 지점. {@code order}가 작을수록 같은 위치에서 먼저 놓는다. */
    private record Event(Position position, int order, double time) {
    }

    private final Timing timing;
    private final List<Point> points;

    private TimingPoints(Timing timing, List<Point> points) {
        this.timing = timing;
        this.points = List.copyOf(points);
    }

    /** {@code timing}의 빨간선 목록. 마디 시작 빨간선은 {@code lastMeasure}까지 만든다. */
    static TimingPoints of(Timing timing, int lastMeasure) {
        List<Event> events = new ArrayList<>();
        for (int measure = 0; measure <= lastMeasure; measure++) {
            Position position = Position.start(measure);
            events.add(new Event(position, MEASURE, timing.millisAt(position)));
        }
        for (Timing.BpmChange change : timing.bpmChanges()) {
            events.add(new Event(change.position(), BPM, change.millis()));
        }
        for (Timing.Stop stop : timing.stops()) {
            events.add(new Event(stop.position(), STOP, stop.millis()));
            events.add(new Event(stop.position(), RESUME, stop.millis() + stop.durationMillis()));
        }
        events.sort(Comparator.comparing(Event::position).thenComparingInt(Event::order));

        List<Timing.BpmChange> bpmChanges = timing.bpmChanges();
        int nextBpmChange = 0;
        double bpmBeatLength = 60000 / bpmChanges.get(0).bpm();
        List<Point> points = new ArrayList<>();
        for (Event event : events) {
            if (event.order() == BPM) {
                bpmBeatLength = 60000 / bpmChanges.get(nextBpmChange++).bpm();
            }
            Position position = event.position();
            double beatLength = event.order() == STOP ? STOP_BEAT_LENGTH : bpmBeatLength;
            int meter = (int) Math.max(1, Math.ceil(timing.measureBeats(position.measure()) - 1e-9));
            boolean omitFirstBarline = event.order() == RESUME || position.index() != 0;

            Point last = points.isEmpty() ? null : points.get(points.size() - 1);
            // 계산 오차로 앞 빨간선보다 이른 시각이 나오지 않게 한다 (.osu는 시간 순이어야 함)
            double time = last == null ? event.time() : Math.max(event.time(), last.time());
            Point point = new Point(time, timing.beatAt(position), beatLength, meter, omitFirstBarline);
            if (last != null && last.time() == time) {
                points.set(points.size() - 1, point);
            } else {
                points.add(point);
            }
        }
        return new TimingPoints(timing, points);
    }

    /** 빨간선 목록 (시간 순). */
    List<Point> points() {
        return points;
    }

    /** .osu의 [TimingPoints] 줄 목록. */
    List<String> lines() {
        return points.stream().map(Point::line).toList();
    }

    /** osu!가 시각 {@code millis}에 그리는 위치(박). */
    double beatAt(double millis) {
        int low = 0;
        int high = points.size() - 1;
        Point current = points.get(0);
        while (low <= high) {
            int middle = (low + high) >>> 1;
            Point point = points.get(middle);
            if (point.time() <= millis) {
                current = point;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return current.beat() + (millis - current.time()) / current.beatLength();
    }

    /**
     * 위치에 놓을 노트의 정수 시각(ms).
     * <p>
     * 반올림한 시각을 기본으로 하고, 반대쪽(내림 또는 올림)이 그려지는 위치가 더 정확하면 그쪽을 쓴다.
     * 어느 쪽이든 판정 오차는 1ms 미만이다.
     */
    long noteTime(Position position) {
        double millis = timing.millisAt(position);
        double beat = timing.beatAt(position);
        long rounded = Math.round(millis);
        if (rounded == millis) {
            return rounded;
        }
        long other = rounded < millis ? rounded + 1 : rounded - 1;
        return Math.abs(beatAt(other) - beat) < Math.abs(beatAt(rounded) - beat) ? other : rounded;
    }
}
