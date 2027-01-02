package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.audio.SongAudio;
import io.github.kl35805.bms2mania.bms.IdBase;
import io.github.kl35805.bms2mania.bms.ParseWarning;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.chart.Position;
import io.github.kl35805.bms2mania.convert.ConversionService;
import io.github.kl35805.bms2mania.osu.BackgroundImage;
import io.github.kl35805.bms2mania.osu.OsuWriter;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableLevel;

class ConversionLogTest {

    private static final BackgroundImage.Report NO_BACKGROUND = new BackgroundImage.Report.None();

    private static final OsuWriter.Spacing NO_SPACING = new OsuWriter.Spacing(0, 0, 0);

    @Test
    void reportsCleanConversion() {
        Path osz = Path.of("out", "a.osz").toAbsolutePath();
        ConversionService.Result result = new ConversionService.Result(osz,
                List.of(new TableLevel(BuiltInTable.STELLA, "12")), List.of(), List.of(), List.of(), 0,
                NO_SPACING, TextEncoding.SHIFT_JIS, true, NO_BACKGROUND, Optional.empty());

        assertEquals(List.of("변환 완료: " + osz, "  Version: st12", "  인코딩: Shift_JIS (자동 판별)",
                "  버린 스크래치 노트: 0개", "  경고 없음", "  배경: 없음"), ConversionLog.lines(result));
    }

    @Test
    void reportsEveryRandomSelectionAndWarning() {
        ConversionService.Result result = new ConversionService.Result(Path.of("a.osz"), List.of(),
                List.of(new ParseWarning(3, "#00111:0", "odd length")),
                List.of(new ChartWarning(Position.start(2), "stacked")),
                List.of(new RandomSelection(10, "#RANDOM 2", 1),
                        new RandomSelection(20, "#RANDOM 3", 1)),
                5,
                NO_SPACING, TextEncoding.EUC_KR, false, NO_BACKGROUND, Optional.empty());

        List<String> lines = ConversionLog.lines(result);

        assertEquals("  Version: Unlisted", lines.get(1));
        assertEquals("  인코딩: EUC-KR (직접 지정)", lines.get(2));
        assertEquals("  버린 스크래치 노트: 5개", lines.get(3));
        assertEquals("  분기 선택: 2개", lines.get(4));
        assertEquals("    " + new RandomSelection(10, "#RANDOM 2", 1).message(), lines.get(5));
        assertEquals("  파싱 경고: 1개", lines.get(7));
        assertEquals("  채보 경고: 1개", lines.get(9));
        assertEquals("  배경: 없음", lines.get(11));
        assertEquals(12, lines.size());
    }

    @Test
    void reportsSpacingAfterDroppedScratch() {
        ConversionService.Result result = new ConversionService.Result(Path.of("a.osz"), List.of(), List.of(),
                List.of(), List.of(), 0, new OsuWriter.Spacing(3, 1, 16), TextEncoding.UTF_8, true,
                NO_BACKGROUND,
                Optional.empty());

        List<String> lines = ConversionLog.lines(result);

        assertEquals("  버린 스크래치 노트: 0개", lines.get(3));
        assertEquals("  가까운 노트 정리: 밀기 3개(최대 16ms), 버림 1개", lines.get(4));
        assertEquals("  경고 없음", lines.get(5));
    }

    @Test
    void omitsSpacingWhenNothingChanged() {
        assertEquals(Optional.empty(), ConversionLog.spacing(NO_SPACING));
    }

    @Test
    void reportsBackground() {
        Path title = Path.of("song", "title.bmp");

        assertEquals("배경: title.bmp (#STAGEFILE, BMP → PNG)",
                ConversionLog.background(
                        new BackgroundImage.Report.Added("STAGEFILE", title, "BMP", "bg.png")));
        assertEquals("배경: back.jpg (#BACKBMP)", ConversionLog.background(
                new BackgroundImage.Report.Added("BACKBMP", Path.of("back.jpg"), "JPEG", "bg.jpg")));
        assertEquals("배경: 파일을 찾지 못함 (title.bmp, back.bmp)",
                ConversionLog.background(
                        new BackgroundImage.Report.Missing(List.of("title.bmp", "back.bmp"))));
        assertEquals("배경: 읽지 못함 (title.bmp: 이미지 형식이 아님)",
                ConversionLog.background(new BackgroundImage.Report.Unreadable(title, "이미지 형식이 아님")));
    }

    @Test
    void reportsAudio() {
        SongAudio.Report audio = new SongAudio.Report(4898, 1256, new TreeMap<>(Map.of(10, "kick.wav")), 1,
                Map.of(Path.of("sound", "broken.ogg"), "ffmpeg failed (exit 1): Invalid data"), 3,
                127.54,
                69977, -6.56, 3_145_728, IdBase.BASE36);

        assertEquals(List.of("음원: 127.5초, mp3 3.0MB (192kbps)", "믹싱: 피크 69977, -6.6dB 줄임",
                "키음: 소리 이벤트 4898개, 파일 1256개", "못 찾은 키음: 1개", "  0A kick.wav",
                "디코딩하지 못한 키음: 1개", "  broken.ogg (ffmpeg failed (exit 1): Invalid data)"),
                ConversionLog.audio(audio));
    }

    @Test
    void writesMissingKeysoundIdInBase62() {
        SongAudio.Report audio = new SongAudio.Report(1, 0, new TreeMap<>(Map.of(36, "low.wav")), 0, Map.of(),
                0,
                1.0, 0, 0.0, 1024, IdBase.BASE62);

        assertTrue(ConversionLog.audio(audio).contains("  0a low.wav"));
    }

    @Test
    void audioWithoutProblemsIsShort() {
        SongAudio.Report audio = new SongAudio.Report(10, 5, new TreeMap<>(), 0, Map.of(), 0, 3.0, 8000, 0.0,
                72_000, IdBase.BASE36);
        ConversionService.Result result = new ConversionService.Result(Path.of("a.osz"), List.of(), List.of(),
                List.of(), List.of(), 0, NO_SPACING, TextEncoding.UTF_8, true, NO_BACKGROUND,
                Optional.of(audio));

        List<String> lines = ConversionLog.lines(result);

        assertEquals(List.of("  경고 없음", "  배경: 없음", "  음원: 3.0초, mp3 0.1MB (192kbps)", "  믹싱: 피크 8000, 줄이지 않음",
                "  키음: 소리 이벤트 10개, 파일 5개"), lines.subList(4, lines.size()));
    }
}
