package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.chart.Chart;

/** ffmpeg 없이 확인하는 부분. 실제 음원 만들기는 ConversionServiceAudioTest. */
class SongAudioTest {

    private static Chart chart(String... lines) {
        return Chart.from(BmsParser.parse(String.join("\n", lines)));
    }

    @Test
    void audioLastsUntilOneSecondAfterTheLastNoteEnds() {
        // BPM 120: 롱노트 끝 = 마디 2 시작 = 4000ms → 5000ms (뒤의 탭 노트보다 늦다)
        Chart chart = chart("#BPM 120", "#00151:01", "#00251:01", "#00112:0001");

        assertEquals(5 * Pcm.SAMPLE_RATE, SongAudio.endFrame(chart));
    }

    @Test
    void chartWithoutNotesGetsOneSecond() {
        assertEquals(Pcm.SAMPLE_RATE, SongAudio.endFrame(chart("#BPM 120", "#00101:01")));
    }
}
