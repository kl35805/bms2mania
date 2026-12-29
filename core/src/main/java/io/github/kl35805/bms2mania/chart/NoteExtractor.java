package io.github.kl35805.bms2mania.chart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.ChannelEvent;

/**
 * {@link BmsChart}의 채널 이벤트에서 7키 레인 노트를 뽑는다.
 * <p>
 * 처리 순서는 다음과 같다.
 * <ol>
 * <li>레인별로 일반 채널(1x)과 롱노트 채널(5x) 오브젝트를 모은다.
 * 같은 위치에 겹치면 파일에서 나중 줄을 쓴다.</li>
 * <li>5x는 두 개씩 짝지어 롱노트로, {@code #LNOBJ} 값은 바로 앞 노트와 묶어 롱노트로 만든다.</li>
 * <li>레인 안에서 겹치는 노트를 정리한다. 같은 위치면 롱노트가 이기고,
 * 롱노트 안(끝점 위치 포함)에 들어온 노트는 뺀다.</li>
 * </ol>
 * 짝이 없는 오브젝트 처리와 겹침 정리는 LR2(OpenLR2 {@code LR2_bmsload.cpp})를 따른다.
 * 스크래치(16, 56)도 같은 방식으로 처리한 뒤 노트에서는 빼고, 키음을 쓰도록 따로 돌려준다.
 */
public final class NoteExtractor {

    /** 레인 0~6 채널 순서. 마지막(레인 7)은 내부용 스크래치. */
    private static final List<String> KEY_CHANNELS = List.of("11", "12", "13", "14", "15", "18", "19", "16");
    private static final int SCRATCH = Note.LANES;

    /**
     * 추출 결과.
     *
     * @param notes    노트 목록 (위치, 레인 순)
     * @param scratch  버린 스크래치 노트 (위치 순, 롱노트는 시작점 하나)
     * @param warnings 경고 (위치 순)
     */
    public record Result(List<Note> notes, List<Sound> scratch, List<ChartWarning> warnings) {

        public Result {
            notes = List.copyOf(notes);
            scratch = List.copyOf(scratch);
            warnings = List.copyOf(warnings);
        }

        /** 버린 스크래치 노트 수 (롱노트는 1개로 센다). */
        public int droppedScratch() {
            return scratch.size();
        }
    }

    /** 레인 정리 전의 노트. 스크래치 레인(7)도 담기 위해 {@link Note} 대신 쓴다. */
    private record Candidate(int lane, Position position, Position end, int wav) {

        boolean isHold() {
            return end != null;
        }
    }

    private NoteExtractor() {
    }

    /** {@code chart}에서 노트를 뽑는다. */
    public static Result extract(BmsChart chart) {
        List<Map<Position, Integer>> normal = new ArrayList<>();
        List<Map<Position, Integer>> longNote = new ArrayList<>();
        for (int lane = 0; lane < KEY_CHANNELS.size(); lane++) {
            normal.add(new TreeMap<>());
            longNote.add(new TreeMap<>());
        }

        List<ChartWarning> warnings = new ArrayList<>();
        List<ChartWarning> ignored = new ArrayList<>(); // 스크래치 경고는 버린다
        Position firstLongNote = null;

        for (ChannelEvent event : chart.events()) {
            String channel = event.channel();
            boolean isLong = channel.charAt(0) == '5';
            int lane = KEY_CHANNELS.indexOf(isLong ? "1" + channel.charAt(1) : channel);
            if (lane < 0 || !(isLong || channel.charAt(0) == '1')) {
                continue; // 프리존(17), 숨김, 지뢰, 2P 등
            }
            Position position = Position.of(event);
            Map<Position, Integer> target = isLong ? longNote.get(lane) : normal.get(lane);
            if (target.put(position, event.value()) != null) {
                (lane == SCRATCH ? ignored : warnings).add(
                        new ChartWarning(position, "같은 위치에 오브젝트가 겹침 (나중 줄 사용)"));
            }
            if (isLong && (firstLongNote == null || position.compareTo(firstLongNote) < 0)) {
                firstLongNote = position;
            }
        }

        OptionalInt lnObj = chart.lnObj();
        if (firstLongNote != null && chart.lnType() == 2) {
            warnings.add(new ChartWarning(firstLongNote, "#LNTYPE 2 미지원 (1번 방식으로 해석)"));
        }
        if (firstLongNote != null && lnObj.isPresent()) {
            warnings.add(new ChartWarning(firstLongNote, "5x 롱노트와 #LNOBJ를 함께 사용"));
        }

        List<Note> notes = new ArrayList<>();
        List<Sound> scratch = new ArrayList<>();
        for (int lane = 0; lane < KEY_CHANNELS.size(); lane++) {
            List<ChartWarning> sink = lane == SCRATCH ? ignored : warnings;
            List<Candidate> candidates = new ArrayList<>();
            pairLongChannel(lane, longNote.get(lane), candidates, sink);
            pairLnObj(lane, normal.get(lane), lnObj, candidates, sink);
            List<Candidate> kept = resolveOverlaps(candidates, sink);
            if (lane == SCRATCH) {
                kept.forEach(c -> scratch.add(new Sound(c.position(), c.wav())));
            } else {
                kept.forEach(c -> notes.add(toNote(c)));
            }
        }

        notes.sort(Comparator.comparing(Note::position).thenComparingInt(Note::lane));
        warnings.sort(Comparator.comparing(ChartWarning::position));
        scratch.sort(Comparator.comparing(Sound::position));
        return new Result(notes, scratch, warnings);
    }

    /** 5x 오브젝트를 시간순으로 두 개씩 짝짓는다. 짝이 없는 마지막 시작점은 일반 노트가 된다. */
    private static void pairLongChannel(int lane, Map<Position, Integer> objects,
            List<Candidate> out, List<ChartWarning> warnings) {
        Position start = null;
        int wav = 0;
        for (Map.Entry<Position, Integer> entry : objects.entrySet()) {
            if (start == null) {
                start = entry.getKey();
                wav = entry.getValue();
            } else {
                out.add(new Candidate(lane, start, entry.getKey(), wav));
                start = null;
            }
        }
        if (start != null) {
            out.add(new Candidate(lane, start, null, wav));
            warnings.add(new ChartWarning(start, "끝점이 없는 롱노트 (일반 노트로 처리)"));
        }
    }

    /**
     * 일반 채널 오브젝트를 노트로 만든다. {@code #LNOBJ} 값이면 바로 앞 노트를 롱노트로 바꾼다.
     * 앞 노트가 없으면 그 자신이 일반 노트가 된다.
     */
    private static void pairLnObj(int lane, Map<Position, Integer> objects, OptionalInt lnObj,
            List<Candidate> out, List<ChartWarning> warnings) {
        int previous = -1; // out 안에서 아직 끝점을 받지 않은 직전 노트의 위치
        for (Map.Entry<Position, Integer> entry : objects.entrySet()) {
            Position position = entry.getKey();
            int value = entry.getValue();
            if (lnObj.isPresent() && value == lnObj.getAsInt()) {
                if (previous >= 0) {
                    Candidate start = out.get(previous);
                    out.set(previous, new Candidate(lane, start.position(), position, start.wav()));
                    previous = -1;
                    continue;
                }
                warnings.add(new ChartWarning(position, "시작점이 없는 #LNOBJ 끝점 (일반 노트로 처리)"));
            }
            out.add(new Candidate(lane, position, null, value));
            previous = out.size() - 1;
        }
    }

    /**
     * 한 레인 안에서 겹치는 노트를 정리한다.
     * 같은 위치면 롱노트를 남기고, 남긴 롱노트의 끝점까지 들어온 노트는 뺀다.
     */
    private static List<Candidate> resolveOverlaps(List<Candidate> candidates, List<ChartWarning> warnings) {
        List<Candidate> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.comparing(Candidate::position)
                .thenComparing(c -> !c.isHold())); // 같은 위치면 롱노트 먼저

        List<Candidate> kept = new ArrayList<>();
        for (Candidate candidate : sorted) {
            Candidate last = kept.isEmpty() ? null : kept.get(kept.size() - 1);
            if (last != null && candidate.position().equals(last.position())) {
                warnings.add(new ChartWarning(candidate.position(), "같은 위치에 노트가 겹침 (롱노트 우선)"));
            } else if (last != null && last.isHold() && candidate.position().compareTo(last.end()) <= 0) {
                warnings.add(new ChartWarning(candidate.position(), "롱노트 안의 노트 제외"));
            } else {
                kept.add(candidate);
            }
        }
        return kept;
    }

    private static Note toNote(Candidate c) {
        return c.isHold()
                ? new Note.Hold(c.lane(), c.position(), c.end(), c.wav())
                : new Note.Tap(c.lane(), c.position(), c.wav());
    }
}
