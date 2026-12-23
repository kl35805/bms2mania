package io.github.kl35805.bms2mania.app;

import java.util.ArrayList;
import java.util.List;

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
        list(lines, "분기 선택", result.randomSelections().stream().map(RandomSelection::message).toList());
        list(lines, "파싱 경고", result.parseWarnings().stream().map(ParseWarning::message).toList());
        list(lines, "채보 경고", result.chartWarnings().stream().map(ChartWarning::message).toList());
        if (result.parseWarnings().isEmpty() && result.chartWarnings().isEmpty()) {
            lines.add("  경고 없음");
        }
        return lines;
    }

    /** 비어 있으면 줄을 넣지 않는다. */
    private static void list(List<String> lines, String title, List<String> messages) {
        if (messages.isEmpty()) {
            return;
        }
        lines.add("  " + title + ": " + messages.size() + "개");
        messages.forEach(message -> lines.add("    " + message));
    }
}
