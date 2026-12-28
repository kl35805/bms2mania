package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * ffmpeg로 소리 파일을 44.1kHz 16비트 스테레오 PCM으로 바꿔 읽는다.
 * <p>
 * 채널 수는 ffmpeg로 바꾸지 않고 직접 맞춘다. ffmpeg는 모노를 스테레오로 바꿀 때 양쪽을 약 -3dB(0.707배)로
 * 줄이는데, BMS 플레이어는 모노 키음을 양쪽에 원래 크기로 낸다. 그래서 원래 채널 수 그대로 WAV로 받아
 * 모노는 양쪽에 같은 값을 넣고, 3채널 이상은 앞의 두 채널(왼쪽·오른쪽)만 쓴다.
 * <p>
 * 키음 수천 개를 하나씩 읽으면 프로세스를 띄우는 시간이 대부분이라, {@link #decodeAll}은 ffmpeg 한 번에
 * 여러 파일을 넣고 각각을 임시 폴더의 WAV로 받는다.
 */
public final class FfmpegDecoder implements AudioDecoder {

    /**
     * ffmpeg 한 번에 넘기는 인자 길이(글자 수)의 한도. Windows 명령줄 한도(32767자)보다 넉넉히 작게 잡는다.
     * 넘으면 나눠서 여러 번 실행한다.
     */
    static final int MAX_COMMAND_LENGTH = 24_000;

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

    @Override
    public List<Pcm> decodeAll(List<Path> files) throws IOException {
        List<Pcm> sounds = new ArrayList<>(files.size());
        if (files.isEmpty()) {
            return sounds;
        }
        Path temp = Files.createTempDirectory("bms2mania-");
        try {
            for (List<Path> batch : batches(files, temp)) {
                sounds.addAll(decodeBatch(batch, temp));
            }
        } finally {
            deleteQuietly(temp);
        }
        return sounds;
    }

    /** 입력 N개를 받아 {@code temp/0.wav}, {@code temp/1.wav}, …로 내보낸다. */
    private List<Pcm> decodeBatch(List<Path> batch, Path temp) throws IOException {
        List<String> args = new ArrayList<>(List.of("-nostdin", "-v", "error", "-y"));
        for (Path file : batch) {
            args.addAll(List.of("-i", file.toAbsolutePath().toString()));
        }
        for (int i = 0; i < batch.size(); i++) {
            args.addAll(outputArgs(i, temp));
        }
        ffmpeg.run(args);
        List<Pcm> sounds = new ArrayList<>(batch.size());
        for (int i = 0; i < batch.size(); i++) {
            Path wav = temp.resolve(i + ".wav");
            sounds.add(fromWav(Files.readAllBytes(wav)));
            Files.delete(wav); // 큰 묶음에서 임시 파일이 쌓이지 않게 바로 지운다
        }
        return sounds;
    }

    private static List<String> outputArgs(int index, Path temp) {
        return List.of("-map", index + ":a:0", "-map_metadata", "-1", "-f", "wav", "-acodec", "pcm_s16le",
                "-ar", String.valueOf(Pcm.SAMPLE_RATE), temp.resolve(index + ".wav").toString());
    }

    /** 인자 길이가 {@link #MAX_COMMAND_LENGTH}를 넘지 않게 나눈다. 파일 하나만으로 넘으면 그 파일만 따로 둔다. */
    static List<List<Path>> batches(List<Path> files, Path temp) {
        int outputLength = argsLength(outputArgs(9999, temp)); // 출력 번호는 넉넉히 4자리로 센다
        List<List<Path>> batches = new ArrayList<>();
        List<Path> current = new ArrayList<>();
        int length = 0;
        for (Path file : files) {
            int added = argsLength(List.of("-i", file.toAbsolutePath().toString())) + outputLength;
            if (!current.isEmpty() && length + added > MAX_COMMAND_LENGTH) {
                batches.add(current);
                current = new ArrayList<>();
                length = 0;
            }
            current.add(file);
            length += added;
        }
        batches.add(current);
        return batches;
    }

    /** 인자 사이의 공백과 따옴표까지 넉넉히 센다. */
    private static int argsLength(List<String> args) {
        return args.stream().mapToInt(arg -> arg.length() + 3).sum();
    }

    /** 임시 폴더를 지운다. 지우지 못해도 디코딩 결과와는 상관없으므로 넘어간다. */
    private static void deleteQuietly(Path dir) {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException | UncheckedIOException e) {
            // 남은 임시 파일은 OS의 임시 폴더 정리에 맡긴다
        }
    }

    /** ffmpeg가 낸 WAV를 읽는다. 표준 출력(파이프)으로 받은 WAV는 크기 칸이 {@code 0xFFFFFFFF}일 수 있다. */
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
