package io.github.kl35805.bms2mania.library;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.BmsParser;

class KeyModeDetectorTest {

    private static boolean sevenKey(String... lines) {
        return KeyModeDetector.isSevenKey(BmsParser.parse(String.join("\n", lines)));
    }

    @Test
    void sevenKeyUsesSixthOrSeventhKey() {
        assertTrue(sevenKey("#00111:01", "#00116:01", "#00118:01"));
        assertTrue(sevenKey("#00119:01"));
    }

    @Test
    void longNoteChannelsCountAsSixthAndSeventhKeys() {
        assertTrue(sevenKey("#00111:01", "#00158:0101"));
        assertTrue(sevenKey("#00159:0101"));
    }

    @Test
    void fiveKeyIsNotSevenKey() {
        assertFalse(sevenKey("#00111:01", "#00112:01", "#00113:01", "#00114:01", "#00115:01", "#00116:01"));
    }

    @Test
    void player2ChannelsAreNotSevenKey() {
        // 14키: 1P 6·7번 키가 있어도 2P 채널이 있으면 아니다
        assertFalse(sevenKey("#00118:01", "#00121:01"));
        assertFalse(sevenKey("#00118:01", "#00141:01")); // 투명
        assertFalse(sevenKey("#00118:01", "#00161:0101")); // 롱노트
        assertFalse(sevenKey("#00118:01", "#001E1:01")); // 지뢰
    }

    @Test
    void emptyChannelDataDoesNotCount() {
        // 00은 빈 칸이라 이벤트가 없다
        assertFalse(sevenKey("#00118:00", "#00111:01"));
        assertTrue(sevenKey("#00121:00", "#00118:01"));
    }

    @Test
    void otherChannelsAreIgnored() {
        // BGM(01), BPM(03), BGA(04), 1P 투명(31), 1P 지뢰(D1)는 판별에 쓰지 않는다
        assertTrue(sevenKey("#00101:01", "#00103:78", "#00104:01", "#00131:01", "#001D1:01", "#00118:01"));
        assertFalse(sevenKey("#00101:01", "#00111:01"));
    }

    @Test
    void usesSelectedRandomBranch() {
        // #RANDOM은 1번 분기를 고르므로 2번 분기의 2P 채널은 보지 않는다
        assertTrue(sevenKey("#RANDOM 2", "#IF 1", "#00118:01", "#ENDIF", "#IF 2", "#00121:01", "#ENDIF"));
        assertFalse(sevenKey("#RANDOM 2", "#IF 1", "#00121:01", "#ENDIF", "#IF 2", "#00118:01", "#ENDIF"));
    }
}
