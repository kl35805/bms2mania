package io.github.kl35805.bms2mania.osu;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.bms.BmsParser;

class BackgroundImageTest {

    @TempDir
    Path dir;

    /** 왼쪽 위가 빨강, 나머지가 파랑인 4×3 이미지. */
    private static BufferedImage image(int type) {
        BufferedImage image = new BufferedImage(4, 3, type);
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 4; x++) {
                image.setRGB(x, y, x == 0 && y == 0 ? 0xFFFF0000 : 0xFF0000FF);
            }
        }
        return image;
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, out));
        return out.toByteArray();
    }

    private static BufferedImage decode(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    private Path file(String name, byte[] content) throws IOException {
        return Files.write(dir.resolve(name), content);
    }

    private BackgroundImage.Result load(String... headers) throws IOException {
        Path bms = Files.writeString(dir.resolve("song.bms"), "");
        return BackgroundImage.load(bms, BmsParser.parse(String.join("\n", headers)));
    }

    // ---- 찾기 ----

    @Test
    void withoutHeaderIsNone() throws IOException {
        BackgroundImage.Result result = load("#TITLE Moon", "#STAGEFILE  ");

        assertEquals(Optional.empty(), result.entry());
        assertEquals(new BackgroundImage.Report.None(), result.report());
    }

    @Test
    void reportsMissingNamesInHeaderOrder() throws IOException {
        BackgroundImage.Result result = load("#BACKBMP back.bmp", "#STAGEFILE title.bmp");

        assertEquals(Optional.empty(), result.entry());
        assertEquals(new BackgroundImage.Report.Missing(List.of("title.bmp", "back.bmp")), result.report());
    }

    @Test
    void prefersStagefile() throws IOException {
        file("title.png", encode(image(BufferedImage.TYPE_INT_RGB), "png"));
        file("back.png", encode(image(BufferedImage.TYPE_INT_RGB), "png"));

        BackgroundImage.Result result = load("#STAGEFILE title.png", "#BACKBMP back.png");

        BackgroundImage.Report.Added added = assertInstanceOf(BackgroundImage.Report.Added.class, result.report());
        assertEquals("STAGEFILE", added.header());
        assertEquals(dir.resolve("title.png"), added.file());
    }

    @Test
    void usesBackbmpWhenStagefileIsMissing() throws IOException {
        file("back.png", encode(image(BufferedImage.TYPE_INT_RGB), "png"));

        BackgroundImage.Result result = load("#STAGEFILE title.png", "#BACKBMP back.png");

        assertEquals("BACKBMP", assertInstanceOf(BackgroundImage.Report.Added.class, result.report()).header());
    }

    @Test
    void usesBackbmpWhenStagefileIsUnreadable() throws IOException {
        file("title.png", "not an image".getBytes());
        file("back.png", encode(image(BufferedImage.TYPE_INT_RGB), "png"));

        BackgroundImage.Result result = load("#STAGEFILE title.png", "#BACKBMP back.png");

        assertEquals("BACKBMP", assertInstanceOf(BackgroundImage.Report.Added.class, result.report()).header());
    }

    @Test
    void reportsUnreadableFile() throws IOException {
        Path title = file("title.png", "not an image".getBytes());

        BackgroundImage.Result result = load("#STAGEFILE title.png");

        assertEquals(Optional.empty(), result.entry());
        assertEquals(new BackgroundImage.Report.Unreadable(title, "이미지 형식이 아님"), result.report());
    }

    @Test
    void findsFileWithOtherExtension() throws IOException {
        Path png = file("title.png", encode(image(BufferedImage.TYPE_INT_RGB), "png"));

        BackgroundImage.Result result = load("#STAGEFILE title.bmp");

        assertEquals(png, assertInstanceOf(BackgroundImage.Report.Added.class, result.report()).file());
    }

    // ---- 형식 ----

    @Test
    void keepsPngAsIs() throws IOException {
        byte[] png = encode(image(BufferedImage.TYPE_INT_RGB), "png");
        file("title.png", png);

        BackgroundImage.Result result = load("#STAGEFILE title.png");

        assertEquals("bg.png", result.entry().orElseThrow().name());
        assertArrayEquals(png, result.entry().orElseThrow().content());
        BackgroundImage.Report.Added added = assertInstanceOf(BackgroundImage.Report.Added.class, result.report());
        assertEquals("PNG", added.format());
        assertFalse(added.converted());
    }

    @Test
    void keepsJpegAsIsEvenWithPngExtension() throws IOException {
        byte[] jpeg = encode(image(BufferedImage.TYPE_INT_RGB), "jpeg");
        file("title.png", jpeg);

        BackgroundImage.Result result = load("#STAGEFILE title.png");

        assertEquals("bg.jpg", result.entry().orElseThrow().name());
        assertArrayEquals(jpeg, result.entry().orElseThrow().content());
        assertEquals("JPEG", assertInstanceOf(BackgroundImage.Report.Added.class, result.report()).format());
    }

    @Test
    void convertsBmpToPng() throws IOException {
        file("title.bmp", encode(image(BufferedImage.TYPE_INT_RGB), "bmp"));

        BackgroundImage.Result result = load("#STAGEFILE title.bmp");

        OszWriter.Entry entry = result.entry().orElseThrow();
        assertEquals("bg.png", entry.name());
        assertEquals(Optional.of("PNG"), BackgroundImage.format(entry.content()));
        BufferedImage png = decode(entry.content());
        assertEquals(4, png.getWidth());
        assertEquals(3, png.getHeight());
        assertEquals(0xFFFF0000, png.getRGB(0, 0));
        assertEquals(0xFF0000FF, png.getRGB(3, 2));
        BackgroundImage.Report.Added added = assertInstanceOf(BackgroundImage.Report.Added.class, result.report());
        assertEquals("BMP", added.format());
        assertTrue(added.converted());
    }

    @Test
    void conversionDropsAlpha() throws IOException {
        BufferedImage transparent = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        transparent.setRGB(0, 0, 0x00123456); // 알파 0

        BufferedImage png = decode(BackgroundImage.png(encode(transparent, "png")));

        assertFalse(png.getColorModel().hasAlpha());
        assertEquals(0xFF123456, png.getRGB(0, 0));
    }

    @Test
    void formatIsEmptyForNonImage() {
        assertEquals(Optional.empty(), BackgroundImage.format("#TITLE Moon".getBytes()));
        assertEquals(Optional.empty(), BackgroundImage.format(new byte[0]));
    }
}
