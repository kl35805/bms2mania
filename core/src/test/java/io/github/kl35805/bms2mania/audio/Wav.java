package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** 테스트용 16비트 PCM WAV 파일을 만든다. 실제 곡의 키음은 저작물이라 레포에 넣지 않는다. */
final class Wav {

    private Wav() {
    }

    /**
     * @param samples 샘플 (채널이 여러 개면 번갈아)
     */
    static Path write(Path file, int sampleRate, int channels, short[] samples) throws IOException {
        int dataSize = samples.length * Short.BYTES;
        ByteBuffer buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes()).putInt(36 + dataSize).put("WAVE".getBytes());
        buffer.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) channels)
                .putInt(sampleRate).putInt(sampleRate * channels * Short.BYTES)
                .putShort((short) (channels * Short.BYTES)).putShort((short) 16);
        buffer.put("data".getBytes()).putInt(dataSize);
        for (short sample : samples) {
            buffer.putShort(sample);
        }
        return Files.write(file, buffer.array());
    }

    /** 같은 값이 이어지는 모노 소리. */
    static Path constant(Path file, int sampleRate, int frames, short value) throws IOException {
        short[] samples = new short[frames];
        Arrays.fill(samples, value);
        return write(file, sampleRate, 1, samples);
    }
}
