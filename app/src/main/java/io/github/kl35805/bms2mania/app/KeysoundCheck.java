package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;

import io.github.kl35805.bms2mania.audio.Ffmpeg;
import io.github.kl35805.bms2mania.audio.FfmpegDecoder;
import io.github.kl35805.bms2mania.audio.KeysoundFinder;
import io.github.kl35805.bms2mania.audio.KeysoundLoader;
import io.github.kl35805.bms2mania.audio.Pcm;
import io.github.kl35805.bms2mania.audio.SoundIds;
import io.github.kl35805.bms2mania.bms.Base36;
import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.BmsFile;
import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.bms.TextEncoding;

/**
 * {@code --keysounds}: BMS 파일 하나의 키음을 찾아 디코딩해 보고 결과를 보여 준다.
 * <p>
 * 변환은 하지 않는다. 키음을 못 찾는 곡, 디코딩이 실패하는 파일, 걸리는 시간과 메모리를 미리 보기 위한 진단이다.
 * 파일 찾기 결과를 먼저 보여 주고, ffmpeg를 실행할 수 없으면 그 뒤에 실패로 끝낸다.
 */
final class KeysoundCheck {

    private KeysoundCheck() {
    }

    static int run(Path bms, Optional<TextEncoding> encoding, Ffmpeg ffmpeg, PrintStream out, PrintStream err) {
        if (!Files.isRegularFile(bms)) {
            err.println("BMS 파일을 찾을 수 없음: " + bms.toAbsolutePath());
            return CommandLine.FAILED;
        }
        long start = System.nanoTime();
        BmsChart chart;
        KeysoundFinder.Result found;
        try {
            BmsFile detected = BmsFile.read(bms);
            BmsFile file = encoding.map(detected::withEncoding).orElse(detected);
            chart = BmsParser.parse(file.text());
            SortedSet<Integer> ids = SoundIds.used(chart);
            found = new KeysoundFinder(bms).find(ids, chart.wavs());
            out.println("인코딩: " + file.encoding().displayName()
                    + (file.encodingDetected() ? " (자동 판별)" : " (직접 지정)"));
            out.println("#WAV 정의: " + chart.wavs().size() + "개");
            out.println("소리를 내는 ID: " + ids.size() + "개 (찾음 " + found.found().size()
                    + ", 못 찾음 " + found.missing().size() + ", 정의 없음 " + found.undefined() + ")");
        } catch (IOException e) {
            err.println("키음을 찾지 못함: " + e);
            return CommandLine.FAILED;
        }
        long distinct = found.found().values().stream().distinct().count();
        out.println("찾은 파일: " + distinct + "개 (" + seconds(start) + "초)");
        out.println("못 찾은 파일: " + found.missing().size() + "개");
        found.missing().forEach((id, name) -> out.println("  " + Base36.format(id) + " " + name));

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
        out.println("가장 긴 소리: " + String.format(Locale.ROOT, "%.1f", longest) + "초");
        out.println("메모리: " + String.format(Locale.ROOT, "%.1f", loaded.bytes() / 1024.0 / 1024.0) + "MB");
        out.println("전체: " + seconds(start) + "초");
        return CommandLine.OK;
    }

    private static String seconds(long start) {
        return String.format(Locale.ROOT, "%.1f", (System.nanoTime() - start) / 1e9);
    }
}
