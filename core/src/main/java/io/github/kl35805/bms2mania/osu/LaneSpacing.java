package io.github.kl35805.bms2mania.osu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * 같은 레인에서 너무 가까운 노트를 osu!에서 칠 수 있게 정리한다.
 * <p>
 * 정수 ms로 바꾸면 순간 이동 구간 등에서 같은 레인 노트가 같은 ms나 1ms 간격으로
 * 붙는다. osu! stable에서는 이런 노트를 오토도 치지 못한다(데스크탑 실험,
 * 2027-01-02).
 * <ul>
 * <li>같은 ms에 2개: 둘 다 Miss. 7개: 1개만 MAX</li>
 * <li>누르는 시각 간격 1ms: 뒤 노트 Miss. 2ms 이상: 10개 연속도 모두 MAX</li>
 * <li>롱노트 끝과 다음 노트 시작: 0ms 간격도 MAX</li>
 * </ul>
 * 그래서 레인마다 시각 순서로 보면서, 노트 시작을 앞 노트 시작 +
 * {@value #MIN_GAP}ms 이상, 앞 롱노트 끝 이후로 민다. 롱노트는 끝도 같은 만큼
 * 민다. {@value #MAX_SHIFT}ms보다 더 밀어야 하는 노트는 버린다. stable의 MAX 판정은
 * ±16.5ms이고 노트 시각은 정수 ms라서, 판정 안에 드는 가장 큰 거리가 16ms다.
 * <p>
 * 고칠 노트가 없으면 받은 목록을 그대로 돌려준다. 그래서 문제없던 채보의 출력은
 * 바뀌지 않는다.
 */
final class LaneSpacing {

    /** 같은 레인에서 누르는 시각 사이의 최소 간격(ms). */
    static final long MIN_GAP = 2;

    /** 노트를 밀 수 있는 최대 거리(ms). MAX 판정(±16.5ms) 안에 드는 가장 큰 정수다. */
    static final long MAX_SHIFT = 16;

    /**
     * osu!에 쓸 노트 하나.
     *
     * @param lane 레인
     * @param time 시작 시각(ms)
     * @param end  롱노트 끝 시각(ms). 일반 노트면 {@code time}과 같다.
     * @param hold 롱노트면 {@code true}
     */
    record Placed(int lane, long time, long end, boolean hold) {

        /** {@code delta}ms 뒤로 민 노트. 롱노트는 끝도 같이 민다. */
        Placed shifted(long delta) {
            return new Placed(lane, time + delta, end + delta, hold);
        }
    }

    /**
     * 정리한 결과.
     *
     * @param notes    정리한 노트. 고친 노트가 없으면 받은 목록 그대로, 있으면 시각 순서
     * @param shifted  민 노트 수
     * @param dropped  버린 노트 수
     * @param maxShift 가장 많이 민 거리(ms)
     */
    record Result(List<Placed> notes, int shifted, int dropped, long maxShift) {

        Result {
            notes = List.copyOf(notes);
        }
    }

    private LaneSpacing() {
    }

    /** {@code notes}를 정리한다. */
    static Result apply(List<Placed> notes) {
        // 레인별, 시각 순서. 시각이 같으면 받은 순서(BMS 위치 순서)
        Integer[] order = new Integer[notes.size()];
        Arrays.setAll(order, i -> i);
        Arrays.sort(order, Comparator.<Integer>comparingInt(i -> notes.get(i).lane())
                .thenComparingLong(i -> notes.get(i).time()).thenComparingInt(i -> i));

        Placed[] placed = new Placed[notes.size()];
        int shifted = 0;
        int dropped = 0;
        long maxShift = 0;
        int lane = -1;
        long lastStart = 0;
        long lastEnd = 0;
        for (int i : order) {
            Placed note = notes.get(i);
            long delta = 0;
            if (note.lane() == lane) {
                delta = Math.max(0, Math.max(lastStart + MIN_GAP, lastEnd) - note.time());
            }
            if (delta > MAX_SHIFT) {
                dropped++;
                continue;
            }
            if (delta > 0) {
                shifted++;
                maxShift = Math.max(maxShift, delta);
            }
            placed[i] = delta > 0 ? note.shifted(delta) : note;
            lane = note.lane();
            lastStart = placed[i].time();
            lastEnd = placed[i].end();
        }
        if (shifted == 0 && dropped == 0) {
            return new Result(notes, 0, 0, 0);
        }

        List<Placed> result = new ArrayList<>();
        for (Placed note : placed) {
            if (note != null) {
                result.add(note);
            }
        }
        // 민 노트가 다른 레인 노트보다 뒤로 갈 수 있어 시각 순서로 다시 놓는다 (같으면 받은 순서)
        result.sort(Comparator.comparingLong(Placed::time));
        return new Result(result, shifted, dropped, maxShift);
    }
}
