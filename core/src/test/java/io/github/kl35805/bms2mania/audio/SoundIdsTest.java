package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.Base36;
import io.github.kl35805.bms2mania.bms.BmsParser;

class SoundIdsTest {

    private static List<String> used(String... lines) {
        return SoundIds.used(BmsParser.parse(String.join("\n", lines))).stream().map(Base36::format).toList();
    }

    @Test
    void collectsBgmLanesAndLongNotes() {
        assertEquals(List.of("01", "02", "03", "04"), used("#00101:01", "#00111:02", "#00119:03", "#00151:0404"));
    }

    @Test
    void includesScratch() {
        // 스크래치 노트는 버리지만 소리는 음원에 넣는다
        assertEquals(List.of("05", "06"), used("#00116:05", "#00156:0606"));
    }

    @Test
    void ignoresHiddenMinesFreeZoneAnd2P() {
        assertEquals(List.of(), used("#00131:01", "#001D1:02", "#00117:03", "#00157:04", "#00121:05", "#00161:06"));
    }

    @Test
    void lnObjEndMakesNoSoundOnLanes() {
        assertEquals(List.of("01"), used("#LNOBJ ZZ", "#00111:01ZZ"));
    }

    @Test
    void lnObjValueStillPlaysAsBgm() {
        assertEquals(List.of("01", "ZZ"), used("#LNOBJ ZZ", "#00111:01ZZ", "#00101:ZZ"));
    }

    @Test
    void sortsAndDeduplicates() {
        assertEquals(List.of("01", "0A"), used("#00111:0A01", "#00211:010A"));
    }
}
