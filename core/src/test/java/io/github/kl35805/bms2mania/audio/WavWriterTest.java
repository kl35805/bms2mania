package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WavWriterTest {

    @Test
    void writesStandardHeader(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("out.wav");

        WavWriter.write(file, new Pcm(new short[] { 1, -2, 3, -4 }));

        ByteBuffer bytes = ByteBuffer.wrap(Files.readAllBytes(file)).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(44 + 8, bytes.limit());
        assertEquals(44 - 8 + 8, bytes.getInt(4)); // RIFF 크기
        assertEquals(1, bytes.getShort(20)); // PCM
        assertEquals(2, bytes.getShort(22)); // 스테레오
        assertEquals(44_100, bytes.getInt(24));
        assertEquals(176_400, bytes.getInt(28)); // 초당 바이트
        assertEquals(16, bytes.getShort(34)); // 16비트
        assertEquals(8, bytes.getInt(40)); // data 크기
        assertEquals(-4, bytes.getShort(50));
    }

    @Test
    void readsBackTheSameSamples(@TempDir Path dir) throws IOException {
        short[] samples = new short[100_000]; // 쓰기 버퍼(64KB)보다 크게
        for (int i = 0; i < samples.length; i++) {
            samples[i] = (short) (i * 7);
        }
        Path file = dir.resolve("long.wav");

        WavWriter.write(file, new Pcm(samples));

        assertArrayEquals(samples, FfmpegDecoder.fromWav(Files.readAllBytes(file)).samples());
    }
}
