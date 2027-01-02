package io.github.kl35805.bms2mania.osu;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.ResourceFinder;

/**
 * BMS의 배경 이미지를 osu!가 읽을 수 있는 파일로 만든다.
 * <p>
 * {@code #STAGEFILE}, {@code #BACKBMP} 순서로 적힌 파일을 찾아, 처음으로 읽을 수 있는
 * 것을 쓴다. 파일 찾기 규칙은 {@link ResourceFinder}와 같고, 적힌 파일이 없으면
 * bmp, png, jpg, jpeg 순서로 확장자만 바꿔 찾는다.
 * <p>
 * PNG와 JPEG는 원본 그대로 넣는다. osu! stable은 BMP를 읽지 못하므로 그 밖의 형식은
 * PNG로 바꾼다. 형식은 확장자가 아니라 파일 내용으로 판별한다. 확장자는
 * {@code .png}인데 내용은 JPEG인 파일이 있기 때문이다.
 */
public final class BackgroundImage {

    /** 배경을 찾을 헤더 (앞쪽이 먼저). */
    public static final List<String> HEADERS = List.of("STAGEFILE", "BACKBMP");

    /** 대신 찾아볼 확장자 (앞쪽이 먼저). */
    static final List<String> EXTENSIONS = List.of("bmp", "png", "jpg", "jpeg");

    /** {@code .osz} 안의 파일 이름 (확장자 제외). */
    static final String NAME = "bg";

    /** 배경을 찾은 결과. */
    public sealed interface Report {

        /** 배경 헤더가 없거나 값이 비어 있다. */
        record None() implements Report {
        }

        /**
         * 적힌 파일을 찾지 못했다.
         *
         * @param names 헤더에 적힌 이름 (헤더 순서)
         */
        record Missing(List<String> names) implements Report {

            public Missing {
                names = List.copyOf(names);
            }
        }

        /**
         * 파일은 찾았지만 이미지로 읽지 못했다.
         *
         * @param file   찾은 파일
         * @param reason 읽지 못한 이유
         */
        record Unreadable(Path file, String reason) implements Report {

            public Unreadable {
                Objects.requireNonNull(file);
                Objects.requireNonNull(reason);
            }
        }

        /**
         * 배경을 넣었다.
         *
         * @param header    쓴 헤더 (예: {@code STAGEFILE})
         * @param file      원본 파일
         * @param format    원본 형식 (예: {@code BMP}, {@code PNG}, {@code JPEG})
         * @param entryName {@code .osz} 안의 파일 이름 (예: {@code bg.png})
         */
        record Added(String header, Path file, String format, String entryName) implements Report {

            public Added {
                Objects.requireNonNull(header);
                Objects.requireNonNull(file);
                Objects.requireNonNull(format);
                Objects.requireNonNull(entryName);
            }

            /** PNG로 바꿨으면 {@code true}, 원본 그대로 넣었으면 {@code false}. */
            public boolean converted() {
                return !keepsOriginal(format);
            }
        }
    }

    /**
     * 만든 결과.
     *
     * @param entry  {@code .osz}에 넣을 파일 (넣을 배경이 없으면 빈 값)
     * @param report 찾은 과정
     */
    public record Result(Optional<OszWriter.Entry> entry, Report report) {

        public Result {
            Objects.requireNonNull(entry);
            Objects.requireNonNull(report);
        }
    }

    private BackgroundImage() {
    }

    /**
     * {@code chart}의 배경 이미지를 찾아 만든다. 배경을 못 찾거나 읽지 못해도 예외를
     * 던지지 않고 결과의 {@link Result#report()}에 남긴다.
     *
     * @param bmsFile BMS 파일 경로. 이 파일이 있는 폴더를 기준으로 찾는다.
     * @param chart   파싱한 BMS
     * @throws IOException 폴더를 읽지 못했을 때
     */
    public static Result load(Path bmsFile, BmsChart chart) throws IOException {
        ResourceFinder finder = new ResourceFinder(bmsFile, EXTENSIONS);
        List<String> names = new ArrayList<>();
        Report.Unreadable unreadable = null;
        for (String header : HEADERS) {
            Optional<String> name = chart.header(header).map(String::strip).filter(value -> !value.isEmpty());
            if (name.isEmpty()) {
                continue;
            }
            names.add(name.get());
            Optional<Path> file = finder.find(name.get());
            if (file.isEmpty()) {
                continue;
            }
            Result result = read(header, file.get());
            if (result.entry().isPresent()) {
                return result;
            }
            if (unreadable == null) {
                unreadable = (Report.Unreadable) result.report();
            }
        }
        if (unreadable != null) {
            return new Result(Optional.empty(), unreadable);
        }
        Report report = names.isEmpty() ? new Report.None() : new Report.Missing(names);
        return new Result(Optional.empty(), report);
    }

    /** 찾은 파일 하나를 읽는다. 읽지 못하면 {@link Report.Unreadable}. */
    static Result read(String header, Path file) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            return unreadable(file, "파일을 읽지 못함 (" + e.getMessage() + ")");
        }
        Optional<String> format = format(bytes);
        if (format.isEmpty()) {
            return unreadable(file, "이미지 형식이 아님");
        }
        if (keepsOriginal(format.get())) {
            String name = NAME + (format.get().equals("PNG") ? ".png" : ".jpg");
            return added(header, file, format.get(), new OszWriter.Entry(name, bytes));
        }
        try {
            return added(header, file, format.get(), new OszWriter.Entry(NAME + ".png", png(bytes)));
        } catch (IOException | RuntimeException e) {
            // 깨진 파일이면 ImageIO가 IllegalArgumentException 등을 던지기도 한다
            return unreadable(file, format.get() + "를 읽지 못함 (" + e.getMessage() + ")");
        }
    }

    /** 파일 내용으로 판별한 형식 이름 (대문자, 예: {@code PNG}, {@code JPEG}, {@code BMP}). */
    static Optional<String> format(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return Optional.empty();
            }
            ImageReader reader = readers.next();
            String name = reader.getFormatName().toUpperCase(Locale.ROOT);
            reader.dispose();
            return Optional.of(name);
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /**
     * 이미지를 PNG로 바꾼다. 알파 채널은 버린다. 32비트 BMP는 알파 값이 0으로 채워진
     * 경우가 있어, 그대로 두면 투명한 배경이 되기 때문이다.
     */
    static byte[] png(byte[] bytes) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null) {
            throw new IOException("no image");
        }
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage rgb = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            image.getRGB(0, y, width, 1, row, 0, width);
            rgb.setRGB(0, y, width, 1, row, 0, width);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(rgb, "png", out)) {
            throw new IOException("no PNG writer");
        }
        return out.toByteArray();
    }

    private static boolean keepsOriginal(String format) {
        return format.equals("PNG") || format.equals("JPEG");
    }

    private static Result added(String header, Path file, String format, OszWriter.Entry entry) {
        return new Result(Optional.of(entry), new Report.Added(header, file, format, entry.name()));
    }

    private static Result unreadable(Path file, String reason) {
        return new Result(Optional.empty(), new Report.Unreadable(file, reason));
    }
}
