package io.github.kl35805.bms2mania.library;

import java.util.Set;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.ChannelEvent;

/**
 * 채보가 7키(1P, 7개 키 + 스크래치)인지 판별한다.
 * <p>
 * 아래 두 조건을 모두 만족하면 7키다.
 * <ul>
 * <li>2P 채널에 오브젝트가 없다: {@code 2x}(일반), {@code 4x}(투명), {@code 6x}(롱노트),
 * {@code Ex}(지뢰)</li>
 * <li>1P 6·7번 키에 오브젝트가 있다: {@code 18}·{@code 19} 또는 롱노트
 * {@code 58}·{@code 59}</li>
 * </ul>
 * 5키(11~15 + 16)는 6·7번 키가 없어서, 14키와 PMS는 2P 채널을 써서 7키가 아니다.
 * {@code #RANDOM}은 파싱할 때 고른 분기만 본다.
 */
public final class KeyModeDetector {

    /** 1P 6·7번 키 채널 (일반, 롱노트). */
    private static final Set<String> SIXTH_AND_SEVENTH_KEYS = Set.of("18", "19", "58", "59");

    /** 2P 채널의 첫 글자: 일반, 투명, 롱노트, 지뢰. */
    private static final String PLAYER_2_KINDS = "246E";

    private KeyModeDetector() {
    }

    /** 7키 채보인지. */
    public static boolean isSevenKey(BmsChart chart) {
        boolean usesSixthOrSeventh = false;
        for (ChannelEvent event : chart.events()) {
            String channel = event.channel();
            if (PLAYER_2_KINDS.indexOf(channel.charAt(0)) >= 0) {
                return false;
            }
            if (SIXTH_AND_SEVENTH_KEYS.contains(channel)) {
                usesSixthOrSeventh = true;
            }
        }
        return usesSixthOrSeventh;
    }
}
