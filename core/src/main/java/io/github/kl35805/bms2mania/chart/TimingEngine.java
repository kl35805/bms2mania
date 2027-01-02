package io.github.kl35805.bms2mania.chart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.ChannelEvent;

/**
 * {@link BmsChart}의 시작 BPM, 마디 길이, BPM 변경, STOP으로 {@link Timing}을 만든다.
 * <ul>
 * <li>마디 길이: 4박 × ch02 배율</li>
 * <li>BPM 변경: ch03(16진수 정수), ch08({@code #BPMxx} 참조)</li>
 * <li>STOP: ch09({@code #STOPxx} 참조), 1 = 온음표의 1/192 → ms = 값 × 1250 / 그 시점
 * BPM</li>
 * <li>같은 위치: ch03 → ch08 → STOP 순서로 반영 (ch08 우선, STOP은 마지막)</li>
 * <li>정의되지 않은 {@code #BPMxx}, {@code #STOPxx} 참조: 경고 후 무시</li>
 * </ul>
 */
public final class TimingEngine {

    private static final int BPM_CHANGE = 0;
    private static final int EXTENDED_BPM_CHANGE = 1;
    private static final int STOP = 2;

    /** 반영할 타이밍 동작 하나. {@code order}가 작을수록 같은 위치에서 먼저 반영한다. */
    private record Action(Position position, int order, double value) {
    }

    private TimingEngine() {
    }

    /** {@code chart}의 타이밍 표를 만든다. */
    public static Timing build(BmsChart chart) {
        int measureCount = ChannelEvent.MAX_MEASURE + 1;
        double[] measureBeats = new double[measureCount];
        double[] measureStartBeats = new double[measureCount];
        double beat = 0;
        for (int measure = 0; measure < measureCount; measure++) {
            measureStartBeats[measure] = beat;
            measureBeats[measure] = 4 * chart.measureLength(measure);
            beat += measureBeats[measure];
        }

        List<ChartWarning> warnings = new ArrayList<>();
        List<Action> actions = collectActions(chart, warnings);

        double bpm = chart.initialBpm();
        double millis = 0;
        double lastBeat = 0;
        List<Timing.Anchor> anchors = new ArrayList<>();
        List<Timing.BpmChange> bpmChanges = new ArrayList<>();
        List<Timing.Stop> stops = new ArrayList<>();
        bpmChanges.add(new Timing.BpmChange(Position.start(0), 0, bpm));

        for (Action action : actions) {
            Position position = action.position();
            double actionBeat = measureStartBeats[position.measure()]
                    + position.fraction() * measureBeats[position.measure()];
            millis += (actionBeat - lastBeat) * 60000 / bpm;
            lastBeat = actionBeat;

            if (action.order() == STOP) {
                double duration = action.value() * 1250 / bpm;
                stops.add(new Timing.Stop(position, millis, duration));
                millis += duration;
            } else {
                bpm = action.value();
                Timing.BpmChange last = bpmChanges.get(bpmChanges.size() - 1);
                if (last.position().equals(position)) {
                    bpmChanges.remove(bpmChanges.size() - 1); // 같은 위치는 나중 값(ch08)이 우선
                }
                bpmChanges.add(new Timing.BpmChange(position, millis, bpm));
            }
            anchors.add(new Timing.Anchor(position, actionBeat, millis, bpm));
        }
        return new Timing(measureStartBeats, measureBeats, chart.initialBpm(), anchors,
                bpmChanges, stops, warnings);
    }

    /** 타이밍 동작을 모아 위치, 같은 위치에서는 반영 순서로 정렬한다. */
    private static List<Action> collectActions(BmsChart chart, List<ChartWarning> warnings) {
        List<Action> actions = new ArrayList<>();
        for (ChannelEvent event : chart.events()) {
            Position position = Position.of(event);
            switch (event.channel()) {
                case "03" -> actions.add(new Action(position, BPM_CHANGE, event.value()));
                case "08" -> {
                    Double bpm = chart.bpms().get(event.value());
                    if (bpm == null) {
                        String id = chart.idBase().format(event.value());
                        warnings.add(new ChartWarning(position, "정의되지 않은 BPM " + id));
                    } else {
                        actions.add(new Action(position, EXTENDED_BPM_CHANGE, bpm));
                    }
                }
                case "09" -> {
                    Double stop = chart.stops().get(event.value());
                    if (stop == null) {
                        String id = chart.idBase().format(event.value());
                        warnings.add(new ChartWarning(position, "정의되지 않은 STOP " + id));
                    } else {
                        actions.add(new Action(position, STOP, stop));
                    }
                }
                default -> {
                    // 타이밍과 관계없는 채널
                }
            }
        }
        actions.sort(Comparator.comparing(Action::position).thenComparingInt(Action::order));
        return actions;
    }
}
