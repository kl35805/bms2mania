package io.github.kl35805.bms2mania.table;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 난이도표에 실린 채보 한 줄.
 * <p>
 * 해시는 MD5와 SHA-256 중 하나 이상 있어야 한다. 표에 따라 한쪽만 제공한다.
 *
 * @param md5    MD5 (소문자 16진수 32자), 없으면 {@code null}
 * @param sha256 SHA-256 (소문자 16진수 64자), 없으면 {@code null}
 * @param level  표에 적힌 레벨 그대로 (예: {@code "12"}, {@code "dl BEGINNER"})
 * @param title  제목, 없으면 빈 문자열
 * @param artist 아티스트, 없으면 빈 문자열
 */
public record TableEntry(String md5, String sha256, String level, String title, String artist) {

    private static final Pattern MD5 = Pattern.compile("[0-9a-f]{32}");
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

    public TableEntry {
        Objects.requireNonNull(level);
        Objects.requireNonNull(title);
        Objects.requireNonNull(artist);
        if (md5 == null && sha256 == null) {
            throw new IllegalArgumentException("no hash");
        }
        if (md5 != null && !MD5.matcher(md5).matches()) {
            throw new IllegalArgumentException("invalid md5: " + md5);
        }
        if (sha256 != null && !SHA256.matcher(sha256).matches()) {
            throw new IllegalArgumentException("invalid sha256: " + sha256);
        }
        if (level.isBlank()) {
            throw new IllegalArgumentException("blank level");
        }
    }
}
