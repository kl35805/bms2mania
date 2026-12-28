package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * ffmpeg로 소리 파일을 44.1kHz 16비트 스테레오 PCM으로 바꿔 읽는다.
 * <p>
 * 채널 수는 ffmpeg로 바꾸지 않고 직접 맞춘다. ffmpeg는 모노를 스테레오로 바꿀 때 양쪽을 약 -3dB(0.707배)로
 * 줄이는데, BMS 플레이어는 모노 키음을 양쪽에 원래 크기로 낸다. 그래서 원래 채널 수 그대로 WAV로 받아
 * 모노는 양쪽에 같은 값을 넣고, 3채널 이상은 앞의 두 채널(왼쪽·오른쪽)만 쓴다.
 */
public final class FfmpegDecoder implements AudioDecoder {

    private final Ffmpeg ffmpeg;

    public FfmpegDecoder(Ffmpeg ffmpeg) {
        this.ffmpeg = Objects.requireNonNull(ffmpeg, "ffmpeg");
    }

    @Override
    public Pcm decode(Path file) throws IOException {
        byte[] wav = ffmpeg.run(List.of("-nostdin", "-v", "error", "-i", file.toAbsolutePath().toString(),
                "-map", "0:a:0", "-map_metadata", "-1", "-f", "wav", "-acodec", "pcm_s16le",
                "-ar", String.valueOf(Pcm.SAMPLE_RATE), "pipe:1"));
        return fromWav(wav);
    }

    /** ffmpeg가 표준 출력으로 낸 WAV를 읽는다. 파이프라서 크기 칸은 {@code 0xFFFFFFFF}일 수 있다. */
    static Pcm fromWav(byte[] wav) throws IOException {
        ByteBuffer buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        if (wav.length < 12 || !id(wav, 0).equals("RIFF") || !id(wav, 8).equals("WAVE")) {
            throw new IOException("unexpected ffmpeg output: not WAV");
        }
        int channels = 0;
        int position = 12;
        while (position + 8 <= wav.length) {
            String id = id(wav, position);
            long size = Integer.toUnsignedLong(buffer.getInt(position + 4));
            position += 8;
            if (id.equals("fmt ")) {
                channels = buffer.getShort(position + 2);
            } else if (id.equals("data")) {
                if (channels <= 0) {
                    throw new IOException("unexpected ffmpeg output: no channels");
                }
                int end = (int) Math.min(wav.length, position + size);
                return toStereo(buffer, position, end, channels);
            }
            position += (int) Math.min(size + (size & 1), wav.length);
        }
        throw new IOException("unexpected ffmpeg output: no data");
    }

    private static Pcm toStereo(ByteBuffer buffer, int start, int end, int channels) {
        int frames = (end - start) / (channels * Short.BYTES);
        short[] samples = new short[frames * Pcm.CHANNELS];
        for (int frame = 0; frame < frames; frame++) {
            int at = start + frame * channels * Short.BYTES;
            short left = buffer.getShort(at);
            short right = channels == 1 ? left : buffer.getShort(at + Short.BYTES);
            samples[frame * 2] = left;
            samples[frame * 2 + 1] = right;
        }
        return new Pcm(samples);
    }

    private static String id(byte[] bytes, int at) {
        return new String(bytes, at, 4, StandardCharsets.US_ASCII);
    }
}
