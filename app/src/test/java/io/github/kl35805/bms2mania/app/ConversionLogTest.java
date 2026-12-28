package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.ParseWarning;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.chart.Position;
import io.github.kl35805.bms2mania.convert.ConversionService;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableLevel;

class ConversionLogTest {

    @Test
    void reportsCleanConversion() {
        Path osz = Path.of("out", "a.osz").toAbsolutePath();
        ConversionService.Result result = new ConversionService.Result(osz,
                List.of(new TableLevel(BuiltInTable.STELLA, "12")), List.of(), List.of(), List.of(), 0,
                TextEncoding.SHIFT_JIS, true, Optional.empty());

        assertEquals(List.of("변환 완료: " + osz, "  Version: st12", "  인코딩: Shift_JIS (자동 판별)",
                "  버린 스크래치 노트: 0개", "  경고 없음"), ConversionLog.lines(result));
    }

    @Test
    void reportsEveryRandomSelectionAndWarning() {
        ConversionService.Result result = new ConversionService.Result(Path.of("a.osz"), List.of(),
                List.of(new ParseWarning(3, "#00111:0", "odd length")),
                List.of(new ChartWarning(Position.start(2), "stacked")),
                List.of(new RandomSelection(10, "#RANDOM 2", 1), new RandomSelection(20, "#RANDOM 3", 1)), 5,
                TextEncoding.EUC_KR, false, Optional.empty());

        List<String> lines = ConversionLog.lines(result);

        assertEquals("  Version: Unlisted", lines.get(1));
        assertEquals("  인코딩: EUC-KR (직접 지정)", lines.get(2));
        assertEquals("  버린 스크래치 노트: 5개", lines.get(3));
        assertEquals("  분기 선택: 2개", lines.get(4));
        assertEquals("    " + new RandomSelection(10, "#RANDOM 2", 1).message(), lines.get(5));
        assertEquals("  파싱 경고: 1개", lines.get(7));
        assertEquals("  채보 경고: 1개", lines.get(9));
        assertEquals(11, lines.size());
    }
}
