package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;

import io.github.kl35805.bms2mania.audio.Ffmpeg;
import io.github.kl35805.bms2mania.audio.FfmpegDecoder;
import io.github.kl35805.bms2mania.audio.KeysoundFinder;
import io.github.kl35805.bms2mania.audio.KeysoundLoader;
import io.github.kl35805.bms2mania.audio.Mixer;
import io.github.kl35805.bms2mania.audio.Pcm;
import io.github.kl35805.bms2mania.audio.SoundEvent;
import io.github.kl35805.bms2mania.audio.WavWriter;
import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.BmsFile;
import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.bms.IdBase;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.chart.Chart;

/**
 * {@code --keysounds}: BMS 파일 하나의 키음을 찾아 디코딩해 보고 결과를 보여 준다.
 * <p>
 * 변환은 하지 않는다. 키음을 못 찾는 곡, 디코딩이 실패하는 파일, 걸리는 시간과
 * 메모리를 미리 보기 위한 진단이다. {@code --wav}를 주면 키음을 합친 음원도 저장한다.
 * 파일 찾기 결과를 먼저 보여 주고, ffmpeg를 실행할 수 없으면 그 뒤에 실패로 끝낸다.
 */
final class KeysoundCheck {

    private KeysoundCheck() {
    }

    static int run(Path bms, Optional<TextEncoding> encoding, Ffmpeg ffmpeg, Optional<Path> wav,
            PrintStream out, PrintStream err) {
        if (!Files.isRegularFile(bms)) {
            err.println("BMS 파일을 찾을 수 없음: " + bms.toAbsolutePath());
            return CommandLine.FAILED;
        }
        long start = System.nanoTime();
        List<SoundEvent> events;
        KeysoundFinder.Result found;
        IdBase idBase;
        try {
            BmsFile detected = BmsFile.read(bms);
            BmsFile file = encoding.map(detected::withEncoding).orElse(detected);
            BmsChart parsed = BmsParser.parse(file.text());
            idBase = parsed.idBase();
            events = SoundEvent.of(Chart.from(parsed));
            SortedSet<Integer> ids = new TreeSet<>(events.stream().map(SoundEvent::wav).toList());
            found = new KeysoundFinder(bms).find(ids, parsed.wavs());
            out.println("인코딩: " + file.encoding().displayName()
                    + (file.encodingDetected() ? " (자동 판별)" : " (직접 지정)"));
            out.println("#WAV 정의: " + parsed.wavs().size() + "개");
            out.println("소리 이벤트: " + events.size() + "개");
            out.println("소리를 내는 ID: " + ids.size() + "개 (찾음 " + found.found().size()
                    + ", 못 찾음 " + found.missing().size() + ", 정의 없음 " + found.undefined() + ")");
        } catch (IOException e) {
            err.println("키음을 찾지 못함: " + e);
            return CommandLine.FAILED;
        }
        long distinct = found.found().values().stream().distinct().count();
        out.println("찾은 파일: " + distinct + "개 (" + seconds(start) + "초)");
        out.println("못 찾은 파일: " + found.missing().size() + "개");
        found.missing().forEach((id, name) -> out.println("  " + idBase.format(id) + " " + name));

        String version;
        try {
            version = ffmpeg.version();
        } catch (IOException e) {
            err.println("ffmpeg를 실행할 수 없음: " + ffmpeg.executable() + " (" + e.getMessage() + ")");
            err.println("ffmpeg를 설치하거나 --ffmpeg로 ffmpeg.exe 경로를 지정해 주세요.");
            return CommandLine.FAILED;
        }
        out.println("ffmpeg: " + version);

        int threads = Runtime.getRuntime().availableProcessors();
        long decodeStart = System.nanoTime();
        KeysoundLoader.Result loaded;
        try {
            loaded = new KeysoundLoader(new FfmpegDecoder(ffmpeg), threads).load(found.found());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            err.println("중단됨");
            return CommandLine.FAILED;
        }
        out.println("디코딩: " + (distinct - loaded.failures().size()) + "개 성공, " + loaded.failures().size()
                + "개 실패 (" + seconds(decodeStart) + "초, 동시에 " + threads + "개)");
        Path folder = bms.toAbsolutePath().getParent();
        for (Map.Entry<Path, String> failure : loaded.failures().entrySet()) {
            out.println("  " + folder.relativize(failure.getKey()) + " (" + failure.getValue() + ")");
        }
        double longest = loaded.sounds().values().stream().mapToDouble(Pcm::seconds).max().orElse(0);
        out.println("가장 긴 소리: " + format(longest) + "초");
        out.println("메모리: " + megabytes(loaded.bytes()) + "MB");

        if (wav.isPresent()) {
            int result = mix(events, loaded, wav.get(), out, err);
            if (result != CommandLine.OK) {
                return result;
            }
        }
        out.println("전체: " + seconds(start) + "초");
        return CommandLine.OK;
    }

    /** 키음을 합쳐 WAV로 저장하고 결과를 보여 준다. */
    private static int mix(List<SoundEvent> events, KeysoundLoader.Result loaded, Path wav, PrintStream out,
            PrintStream err) {
        long start = System.nanoTime();
        Mixer.Result mixed;
        try {
            mixed = Mixer.mix(events, loaded.sounds());
        } catch (IllegalArgumentException e) {
            err.println("음원을 만들지 못함: " + e.getMessage());
            return CommandLine.FAILED;
        }
        String level = mixed.gain() < 1.0
                ? format(mixed.gainDb()) + "dB 줄임"
                : "줄이지 않음";
        out.println("믹싱: " + format(mixed.pcm().seconds()) + "초, 피크 " + mixed.peak() + ", " + level
                + " (" + seconds(start) + "초)");
        out.println("건너뛴 소리: " + mixed.skipped() + "개 (못 찾았거나 디코딩하지 못한 키음)");
        try {
            WavWriter.write(wav, mixed.pcm());
        } catch (IOException e) {
            err.println("WAV를 저장하지 못함: " + e);
            return CommandLine.FAILED;
        }
        out.println("WAV: " + wav.toAbsolutePath() + " (" + megabytes(mixed.pcm().bytes()) + "MB)");
        return CommandLine.OK;
    }

    private static String seconds(long start) {
        return format((System.nanoTime() - start) / 1e9);
    }

    private static String megabytes(long bytes) {
        return format(bytes / 1024.0 / 1024.0);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
