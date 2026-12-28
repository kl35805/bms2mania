package io.github.kl35805.bms2mania.audio;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** {@link Pcm}을 16비트 PCM WAV 파일로 저장한다. */
public final class WavWriter {

    private static final int HEADER_BYTES = 44;

    private WavWriter() {
    }

    /** {@code file}에 저장한다. 이미 있으면 덮어쓴다. */
    public static void write(Path file, Pcm pcm) throws IOException {
        long dataBytes = pcm.bytes();
        if (dataBytes > 0xFFFF_FFFFL - (HEADER_BYTES - 8)) {
            throw new IOException("too large for WAV: " + dataBytes + " bytes");
        }
        ByteBuffer header = ByteBuffer.allocate(HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        header.put(ascii("RIFF")).putInt((int) (HEADER_BYTES - 8 + dataBytes)).put(ascii("WAVE"));
        header.put(ascii("fmt ")).putInt(16).putShort((short) 1).putShort((short) Pcm.CHANNELS)
                .putInt(Pcm.SAMPLE_RATE).putInt(Pcm.SAMPLE_RATE * Pcm.CHANNELS * Short.BYTES)
                .putShort((short) (Pcm.CHANNELS * Short.BYTES)).putShort((short) 16);
        header.put(ascii("data")).putInt((int) dataBytes);

        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(file))) {
            out.write(header.array());
            ByteBuffer chunk = ByteBuffer.allocate(64 * 1024).order(ByteOrder.LITTLE_ENDIAN);
            for (short sample : pcm.samples()) {
                if (!chunk.hasRemaining()) {
                    out.write(chunk.array(), 0, chunk.position());
                    chunk.clear();
                }
                chunk.putShort(sample);
            }
            out.write(chunk.array(), 0, chunk.position());
        }
    }

    private static byte[] ascii(String id) {
        return id.getBytes(StandardCharsets.US_ASCII);
    }
}
