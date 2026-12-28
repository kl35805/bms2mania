package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import org.junit.jupiter.api.Test;

/** ffmpeg가 내는 WAV를 읽는 부분. ffmpeg 없이 돈다. */
class FfmpegDecoderWavTest {

    /** 파이프로 받은 것처럼 크기 칸이 0xFFFFFFFF인 WAV. */
    private static byte[] piped(int channels, short... samples) {
        ByteBuffer buffer = ByteBuffer.allocate(44 + samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes()).putInt(-1).put("WAVE".getBytes());
        buffer.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) channels).putInt(44_100)
                .putInt(44_100 * channels * 2).putShort((short) (channels * 2)).putShort((short) 16);
        buffer.put("data".getBytes()).putInt(-1);
        for (short sample : samples) {
            buffer.putShort(sample);
        }
        return buffer.array();
    }

    @Test
    void monoGoesToBothSidesAtFullVolume() throws IOException {
        Pcm pcm = FfmpegDecoder.fromWav(piped(1, (short) 1000, (short) -2000));

        assertArrayEquals(new short[] { 1000, 1000, -2000, -2000 }, pcm.samples());
    }

    @Test
    void stereoIsKept() throws IOException {
        Pcm pcm = FfmpegDecoder.fromWav(piped(2, (short) 1, (short) 2, (short) 3, (short) 4));

        assertArrayEquals(new short[] { 1, 2, 3, 4 }, pcm.samples());
    }

    @Test
    void moreChannelsKeepFrontLeftAndRight() throws IOException {
        Pcm pcm = FfmpegDecoder.fromWav(piped(3, (short) 1, (short) 2, (short) 9, (short) 3, (short) 4, (short) 9));

        assertArrayEquals(new short[] { 1, 2, 3, 4 }, pcm.samples());
    }

    @Test
    void notWavFails() {
        assertThrows(IOException.class, () -> FfmpegDecoder.fromWav("ffmpeg error".getBytes()));
    }
}
