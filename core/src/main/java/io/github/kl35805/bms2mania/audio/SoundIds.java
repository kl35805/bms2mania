package io.github.kl35805.bms2mania.audio;

import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.ChannelEvent;

/**
 * 곡에서 실제로 소리를 내는 {@code #WAV} ID를 모은다.
 * <p>
 * 키음은 모두 음원 하나에 섞으므로, 입력과 관계없이 나는 소리만 고른다.
 * <ul>
 * <li>BGM(01), 1P 레인(11~16, 18, 19), 1P 롱노트(51~56, 58, 59). 버리는 스크래치도
 * 포함한다.</li>
 * <li>{@code #LNOBJ} 값은 롱노트 끝 표시라서 레인에서는 소리를 내지 않는다.</li>
 * <li>숨김 노트(3x), 지뢰(Dx), 프리존(17, 57), 2P 채널은 넣지 않는다.</li>
 * </ul>
 */
public final class SoundIds {

    private static final Set<String> LANES = Set.of("11", "12", "13", "14", "15", "16", "18", "19");
    private static final Set<String> LONG_LANES = Set.of("51", "52", "53", "54", "55", "56", "58", "59");

    private SoundIds() {
    }

    /** 소리를 내는 ID (오름차순). {@code #WAV} 정의가 없는 ID도 들어 있을 수 있다. */
    public static SortedSet<Integer> used(BmsChart chart) {
        int lnObj = chart.lnObj().orElse(-1);
        SortedSet<Integer> ids = new TreeSet<>();
        for (ChannelEvent event : chart.events()) {
            String channel = event.channel();
            boolean lane = LANES.contains(channel) && event.value() != lnObj;
            if (channel.equals("01") || lane || LONG_LANES.contains(channel)) {
                ids.add(event.value());
            }
        }
        return ids;
    }
}
