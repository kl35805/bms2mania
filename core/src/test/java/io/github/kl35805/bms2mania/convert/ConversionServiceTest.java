package io.github.kl35805.bms2mania.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.audio.Ffmpeg;
import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.osu.BackgroundImage;
import io.github.kl35805.bms2mania.osu.OsuWriter;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableEntry;
import io.github.kl35805.bms2mania.table.TableIndex;
import io.github.kl35805.bms2mania.table.TableLevel;

class ConversionServiceTest {

    /** 어느 표에도 없는 상태. */
    private static final TableIndex NO_TABLES = TableIndex.of(Map.of());

    /** BMS 파일을 UTF-8로 만든다. */
    private static Path bms(Path dir, String... lines) throws IOException {
        return Files.writeString(dir.resolve("chart.bms"), String.join("\r\n", lines), StandardCharsets.UTF_8);
    }

    /** zip 안의 파일 이름과 텍스트 내용. */
    private static Map<String, String> read(Path osz) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        try (InputStream in = Files.newInputStream(osz);
                ZipInputStream zip = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return files;
    }

    // ---- 출력 파일 ----

    @Test
    void writesOszWithOnlyOsuFile(@TempDir Path dir) throws IOException {
        Path bms = bms(dir, "#TITLE Moon", "#ARTIST Artist", "#BPM 120", "#00111:01");

        ConversionService.Result result = ConversionService.convertChartOnly(bms, dir, NO_TABLES);

        String md5 = ChartHash.of(Files.readAllBytes(bms)).md5();
        assertEquals(dir.resolve("Artist - Moon [Unlisted] (" + md5.substring(0, 8) + ").osz"), result.osz());
        Map<String, String> files = read(result.osz());
        assertEquals(List.of("Artist - Moon (bms2mania) [Unlisted].osu"), List.copyOf(files.keySet()));
        String osu = files.values().iterator().next();
        assertTrue(osu.contains("Title:Moon\r\n"));
        assertTrue(osu.contains("Version:Unlisted\r\nSource:\r\nTags:\r\n"));
        assertEquals(List.of(), result.levels());
        assertTrue(osu.contains("36,192,2000,1,0,0:0:0:0:\r\n")); // 120 BPM에서 마디 1 = 2000ms
        assertTrue(osu.contains("[Events]\r\n\r\n"));
        assertEquals(new BackgroundImage.Report.None(), result.background());
        assertEquals(new OsuWriter.Spacing(0, 0, 0), result.spacing());
        assertTrue(result.audio().isEmpty());
    }

    @Test
    void chartOnlyAddsBackgroundImage(@TempDir Path dir) throws IOException {
        Path bms = bms(dir, "#TITLE Moon", "#ARTIST Artist", "#STAGEFILE title.bmp", "#00111:01");
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "bmp", dir.resolve("title.bmp").toFile());

        ConversionService.Result result = ConversionService.convertChartOnly(bms, dir.resolve("out"), NO_TABLES);

        Map<String, String> files = read(result.osz());
        String osuName = "Artist - Moon (bms2mania) [Unlisted].osu";
        assertEquals(List.of(osuName, "bg.png"), List.copyOf(files.keySet()));
        assertTrue(files.get(osuName).contains("[Events]\r\n0,0,\"bg.png\",0,0\r\n"));
        assertEquals(new BackgroundImage.Report.Added("STAGEFILE", dir.resolve("title.bmp"), "BMP", "bg.png"),
                result.background());
    }

    @Test
    void withAudioFailsWhenFfmpegCannotRun(@TempDir Path dir) throws IOException {
        Path bms = bms(dir, "#TITLE Moon", "#00111:01");
        Path out = dir.resolve("out");

        IOException e = assertThrows(IOException.class, () -> ConversionService.convertWithAudio(bms, out,
                NO_TABLES, Optional.empty(), new Ffmpeg("no-such-ffmpeg-bms2mania")));

        assertTrue(e.getMessage().startsWith("cannot run ffmpeg: no-such-ffmpeg-bms2mania"), e.getMessage());
        assertFalse(Files.exists(out)); // .osz를 만들기 전에 멈춘다
    }

    @Test
    void usesTableLevels(@TempDir Path dir) throws IOException {
        Path bms = bms(dir, "#TITLE Moon", "#ARTIST Artist", "#00111:01");
        String md5 = ChartHash.of(Files.readAllBytes(bms)).md5();
        TableIndex tables = TableIndex.of(Map.of(
                BuiltInTable.STELLA, List.of(new TableEntry(md5, null, "12", "", "")),
                BuiltInTable.DYSTOPIA, List.of(new TableEntry(md5, null, "7", "", ""))));

        ConversionService.Result result = ConversionService.convertChartOnly(bms, dir, tables);

        assertEquals(List.of(new TableLevel(BuiltInTable.STELLA, "12"), new TableLevel(BuiltInTable.DYSTOPIA, "7")),
                result.levels());
        assertEquals("st12 \u00B7 dy7", result.version());
        assertEquals(dir.resolve("Artist - Moon [st12 \u00B7 dy7].osz"), result.osz());
        Map<String, String> files = read(result.osz());
        assertEquals(List.of("Artist - Moon (bms2mania) [st12 \u00B7 dy7].osu"), List.copyOf(files.keySet()));
        String osu = files.values().iterator().next();
        assertTrue(osu.contains("Version:st12 \u00B7 dy7\r\n"));
        assertTrue(osu.contains("Tags:st12 dy7\r\n"));
    }

    @Test
    void createsMissingOutputDirectory(@TempDir Path dir) throws IOException {
        Path out = dir.resolve("out/osz");

        ConversionService.Result result = ConversionService.convertChartOnly(bms(dir, "#00111:01"), out, NO_TABLES);

        assertEquals(out, result.osz().getParent());
        assertTrue(Files.isRegularFile(result.osz()));
    }

    @Test
    void sameInputGivesSameOsz(@TempDir Path dir) throws IOException {
        Path bms = bms(dir, "#TITLE Moon", "#00111:01");

        Path first = ConversionService.convertChartOnly(bms, dir, NO_TABLES).osz();
        Map<String, String> before = read(first);
        Path second = ConversionService.convertChartOnly(bms, dir, NO_TABLES).osz();

        assertEquals(first, second);
        assertEquals(before, read(second));
    }

    // ---- 인코딩 ----

    /** 반각 가타카나만 있는 Shift_JIS 파일. 자동 판별은 EUC-KR로 틀린다 (알려진 한계). */
    private static Path halfwidthKatakana(Path dir) throws IOException {
        String text = String.join("\r\n", "#TITLE ｶﾀｶﾅ", "#ARTIST ｱｰﾃｨｽﾄ", "#00111:01");
        return Files.write(dir.resolve("kana.bms"), text.getBytes(TextEncoding.SHIFT_JIS.charset()));
    }

    @Test
    void detectsEncodingByDefault(@TempDir Path dir) throws IOException {
        ConversionService.Result result = ConversionService.convertChartOnly(halfwidthKatakana(dir), dir, NO_TABLES);

        assertEquals(TextEncoding.EUC_KR, result.encoding());
        assertTrue(result.encodingDetected());
    }

    @Test
    void chosenEncodingFixesTitleAndFileName(@TempDir Path dir) throws IOException {
        Path bms = halfwidthKatakana(dir);
        String md5 = ChartHash.of(Files.readAllBytes(bms)).md5();

        ConversionService.Result result = ConversionService.convertChartOnly(bms, dir, NO_TABLES,
                Optional.of(TextEncoding.SHIFT_JIS));

        assertEquals(TextEncoding.SHIFT_JIS, result.encoding());
        assertFalse(result.encodingDetected());
        // 해시는 원본 바이트로 구하므로 인코딩과 상관없이 같다
        assertEquals(dir.resolve("ｱｰﾃｨｽﾄ - ｶﾀｶﾅ [Unlisted] (" + md5.substring(0, 8) + ").osz"), result.osz());
        String osu = read(result.osz()).values().iterator().next();
        assertTrue(osu.contains("Title:ｶﾀｶﾅ\r\n"));
        assertTrue(osu.contains("Artist:ｱｰﾃｨｽﾄ\r\n"));
    }

    // ---- 결과 보고 ----

    @Test
    void reportsRandomSelections(@TempDir Path dir) throws IOException {
        Path bms = bms(dir, "#RANDOM 2", "#IF 1", "#00111:01", "#ENDIF", "#IF 2", "#00112:01", "#ENDIF", "#ENDRANDOM");

        ConversionService.Result result = ConversionService.convertChartOnly(bms, dir, NO_TABLES);

        assertEquals(1, result.randomSelections().size());
        assertEquals("1행: #RANDOM 2 → 1", result.randomSelections().get(0).message());
    }

    @Test
    void reportsDroppedScratch(@TempDir Path dir) throws IOException {
        ConversionService.Result result = ConversionService.convertChartOnly(bms(dir, "#00116:0101", "#00111:01"), dir,
                NO_TABLES);

        assertEquals(2, result.droppedScratch());
    }

    @Test
    void reportsParseWarnings(@TempDir Path dir) throws IOException {
        ConversionService.Result result = ConversionService.convertChartOnly(bms(dir, "#00111:010", "#00211:01"), dir,
                NO_TABLES);

        assertEquals(1, result.parseWarnings().size());
        assertEquals(1, result.parseWarnings().get(0).lineNumber());
    }

    @Test
    void reportsChartAndWriterWarningsInPositionOrder(@TempDir Path dir) throws IOException {
        // 마디 2: 같은 위치에 오브젝트가 겹침 (채보 해석)
        // 마디 1: 1200 BPM에서 1/1000 마디 = 0.2ms 길이 롱노트 (.osu 작성)
        Path bms = bms(dir, "#BPM 1200",
                "#00211:01", "#00211:02",
                "#00151:0101" + "00".repeat(998));

        List<ChartWarning> warnings = ConversionService.convertChartOnly(bms, dir, NO_TABLES).chartWarnings();

        assertEquals(2, warnings.size());
        assertEquals(1, warnings.get(0).position().measure());
        assertEquals(2, warnings.get(1).position().measure());
    }
}
