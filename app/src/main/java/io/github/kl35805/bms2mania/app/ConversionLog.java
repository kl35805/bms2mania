package io.github.kl35805.bms2mania.app;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import io.github.kl35805.bms2mania.audio.Mp3Encoder;
import io.github.kl35805.bms2mania.audio.SongAudio;
import io.github.kl35805.bms2mania.bms.Base36;
import io.github.kl35805.bms2mania.bms.ParseWarning;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.convert.ConversionService;
import io.github.kl35805.bms2mania.osu.BackgroundImage;
import io.github.kl35805.bms2mania.osu.OsuWriter;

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
        spacing(result.spacing()).ifPresent(line -> lines.add("  " + line));
        List<String> details = new ArrayList<>();
        list(details, "분기 선택", result.randomSelections().stream().map(RandomSelection::message).toList());
        list(details, "파싱 경고", result.parseWarnings().stream().map(ParseWarning::message).toList());
        list(details, "채보 경고", result.chartWarnings().stream().map(ChartWarning::message).toList());
        details.forEach(line -> lines.add("  " + line));
        if (result.parseWarnings().isEmpty() && result.chartWarnings().isEmpty()) {
            lines.add("  경고 없음");
        }
        lines.add("  " + background(result.background()));
        result.audio().ifPresent(audio -> audio(audio).forEach(line -> lines.add("  " + line)));
        return lines;
    }

    /**
     * 같은 레인에서 너무 가까운 노트를 정리한 한 줄. 정리한 노트가 없으면 빈 값.
     * 명령줄 변환도 이 줄을 그대로 쓴다.
     * 예: {@code 가까운 노트 정리: 밀기 20973개(최대 16ms), 버림 1023개}
     */
    static Optional<String> spacing(OsuWriter.Spacing spacing) {
        if (spacing.unchanged()) {
            return Optional.empty();
        }
        return Optional.of("가까운 노트 정리: 밀기 " + spacing.shifted() + "개(최대 " + spacing.maxShift() + "ms), 버림 "
                + spacing.dropped() + "개");
    }

    /** 배경 이미지를 찾은 과정 한 줄. 명령줄 변환도 이 줄을 그대로 쓴다. */
    static String background(BackgroundImage.Report report) {
        return "배경: " + switch (report) {
            case BackgroundImage.Report.None _ -> "없음";
            case BackgroundImage.Report.Missing m -> "파일을 찾지 못함 (" + String.join(", ", m.names()) + ")";
            case BackgroundImage.Report.Unreadable u -> "읽지 못함 (" + u.file().getFileName() + ": " + u.reason() + ")";
            case BackgroundImage.Report.Added a -> added(a);
        };
    }

    /** 예: {@code title.bmp (#STAGEFILE, BMP → PNG)} */
    private static String added(BackgroundImage.Report.Added added) {
        String how = added.converted() ? ", " + added.format() + " → PNG" : "";
        return added.file().getFileName() + " (#" + added.header() + how + ")";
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
