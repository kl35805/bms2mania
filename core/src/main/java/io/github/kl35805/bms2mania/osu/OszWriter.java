package io.github.kl35805.bms2mania.osu;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 파일 목록을 {@code .osz}로 묶는다.
 * <p>
 * {@code .osz}는 이름만 다른 zip 파일이다. 파일 이름은 UTF-8로 저장하고 zip의 UTF-8 표시를 켠다.
 * osu! stable이 이렇게 만든 일본어 파일 이름을 문제없이 읽는 것을 확인했다.
 * <p>
 * 같은 폴더의 임시 파일에 먼저 쓴 뒤 옮기므로, 쓰다가 실패해도 깨진 {@code .osz}가 남지 않는다.
 * 같은 이름의 파일이 이미 있으면 덮어쓴다.
 */
public final class OszWriter {

    private OszWriter() {
    }

    /**
     * {@code .osz}에 넣을 파일 하나.
     * <p>
     * 이름에는 폴더 구분자({@code /}, {@code \})를 쓸 수 없다. 모든 파일은 {@code .osz}의 최상위에 들어간다.
     *
     * @param name    파일 이름
     * @param content 파일 내용. 만들 때 복사하므로 원본 배열을 바꿔도 영향이 없다.
     */
    public record Entry(String name, byte[] content) {

        public Entry {
            Objects.requireNonNull(name);
            Objects.requireNonNull(content);
            if (name.isBlank() || name.contains("/") || name.contains("\\")) {
                throw new IllegalArgumentException("invalid entry name: " + name);
            }
            content = content.clone();
        }

        /** 텍스트 파일. UTF-8로 저장한다. */
        public static Entry text(String name, String text) {
            return new Entry(name, text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** 파일 목록을 {@code osz}에 쓴다. 이름이 겹치는 파일이 있으면 아무것도 쓰지 않고 예외를 던진다. */
    public static void write(Path osz, List<Entry> entries) throws IOException {
        checkUniqueNames(entries);

        Path temp = Files.createTempFile(osz.toAbsolutePath().getParent(), ".bms2mania-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temp);
                    ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
                for (Entry entry : entries) {
                    zip.putNextEntry(new ZipEntry(entry.name()));
                    zip.write(entry.content());
                    zip.closeEntry();
                }
            }
            Files.move(temp, osz, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void checkUniqueNames(List<Entry> entries) {
        Set<String> names = new HashSet<>();
        for (Entry entry : entries) {
            // Windows는 대소문자를 구분하지 않으므로 대소문자만 다른 이름도 겹치는 것으로 본다
            if (!names.add(entry.name().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("duplicate entry name: " + entry.name());
            }
        }
    }
}
