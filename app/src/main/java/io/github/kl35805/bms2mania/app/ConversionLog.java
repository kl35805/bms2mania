package io.github.kl35805.bms2mania.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.kl35805.bms2mania.audio.Mp3Encoder;
import io.github.kl35805.bms2mania.audio.SongAudio;
import io.github.kl35805.bms2mania.bms.Base36;
import io.github.kl35805.bms2mania.bms.ParseWarning;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.convert.ConversionService;

/**
 * 변환 리포트를 로그 줄로 만든다. {@code #RANDOM} 선택과 경고는 모두 보여 준다.
 * JavaFX와 떼어 두어 화면 없이 테스트한다.
 */
final class ConversionLog {

    private ConversionLog() {
    }

    static List<String> lines(ConversionService.Result result) {
        List<String> lines = new ArrayList<>();
        lines.add("변환 완료: " + result.osz().toAbsolutePath());
        lines.add("  Version: " + result.version());
        String how = result.encodingDetected() ? " (자동 판별)" : " (직접 지정)";
        lines.add("  인코딩: " + result.encoding().displayName() + how);
        lines.add("  버린 스크래치 노트: " + result.droppedScratch() + "개");
        List<String> details = new ArrayList<>();
        list(details, "분기 선택", result.randomSelections().stream().map(RandomSelection::message).toList());
        list(details, "파싱 경고", result.parseWarnings().stream().map(ParseWarning::message).toList());
        list(details, "채보 경고", result.chartWarnings().stream().map(ChartWarning::message).toList());
        details.forEach(line -> lines.add("  " + line));
        if (result.parseWarnings().isEmpty() && result.chartWarnings().isEmpty()) {
            lines.add("  경고 없음");
        }
        result.audio().ifPresent(audio -> audio(audio).forEach(line -> lines.add("  " + line)));
        return lines;
    }

    /** 음원을 만든 과정. 명령줄 변환도 이 줄을 그대로 쓴다. */
    static List<String> audio(SongAudio.Report audio) {
        List<String> lines = new ArrayList<>();
        lines.add("음원: " + format(audio.seconds()) + "초, mp3 " + format(audio.mp3Bytes() / 1024.0 / 1024.0)
                + "MB (" + Mp3Encoder.BITRATE_KBPS + "kbps)");
        String level = audio.gainDb() < 0 ? format(audio.gainDb()) + "dB 줄임" : "줄이지 않음";
        lines.add("믹싱: 피크 " + audio.peak() + ", " + level);
        lines.add("키음: 소리 이벤트 " + audio.events() + "개, 파일 " + audio.files() + "개");
        List<String> missing = new ArrayList<>();
        audio.missing().forEach((id, name) -> missing.add(Base36.format(id) + " " + name));
        list(lines, "못 찾은 키음", missing);
        List<String> failures = new ArrayList<>();
        audio.failures().forEach((file, reason) -> failures.add(file.getFileName() + " (" + reason + ")"));
        failures.sort(null);
        list(lines, "디코딩하지 못한 키음", failures);
        return lines;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** 비어 있으면 줄을 넣지 않는다. */
    private static void list(List<String> lines, String title, List<String> messages) {
        if (messages.isEmpty()) {
            return;
        }
        lines.add(title + ": " + messages.size() + "개");
        messages.forEach(message -> lines.add("  " + message));
    }
}
