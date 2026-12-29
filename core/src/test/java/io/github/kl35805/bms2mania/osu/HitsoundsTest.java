package io.github.kl35805.bms2mania.osu;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class HitsoundsTest {

    @Test
    void silencesHitnormalAndAdditionsOfTheNormalSet() {
        List<String> names = Hitsounds.silent().stream().map(OszWriter.Entry::name).toList();

        assertEquals(List.of("normal-hitnormal.wav", "normal-hitwhistle.wav", "normal-hitfinish.wav",
                "normal-hitclap.wav"), names);
    }

    @Test
    void silentWavIsAnEmptyPcmWav() {
        ByteBuffer wav = ByteBuffer.wrap(Hitsounds.silentWav()).order(ByteOrder.LITTLE_ENDIAN);

        assertEquals(44, wav.limit());
        assertEquals("RIFF", new String(Hitsounds.silentWav(), 0, 4, StandardCharsets.US_ASCII));
        assertEquals(36, wav.getInt(4));
        assertEquals(1, wav.getShort(20)); // PCM
        assertEquals(44_100, wav.getInt(24));
        assertEquals(0, wav.getInt(40)); // data 크기
    }
}
