package io.github.kl35805.bms2mania.osu;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.table.LevelFormatter;

/**
 * {@code .osz} 파일과 그 안에 넣는 {@code .osu} 파일의 이름.
 * <p>
 * Windows에서 파일 이름에 쓸 수 없는 문자({@code \ / : * ? " < > |})와 제어 문자는 밑줄({@code _})로
 * 바꾸고,
 * Windows가 지워 버리는 끝 공백·점은 미리 지운다. 제목이나 아티스트가 비어 있으면 {@value #UNKNOWN}을 쓴다.
 * 한글·일본어 같은 유니코드 문자는 그대로 둔다. osu! stable이 유니코드 이름을 문제없이 읽는 것을 확인했다.
 * <p>
 * Version이 {@link LevelFormatter#UNLISTED}인 채보는 제목이 같은 다른 채보와 이름이 겹치지 않도록
 * {@code .osz} 이름 끝에 원본 파일 MD5의 앞 8자리를 붙인다.
 */
public final class OszNames {

    /** Unlisted 채보 이름에 붙이는 해시 길이. */
    static final int HASH_LENGTH = 8;

    /** 제목이나 아티스트가 비어 있을 때 대신 쓰는 이름. */
    static final String UNKNOWN = "Unknown";

    private static final String FORBIDDEN = "\\/:*?\"<>|";

    private OszNames() {
    }

    /**
     * {@code Artist - Title [Version].osz}.
     * <p>
     * Unlisted면 {@code Artist - Title [Unlisted] (a1b2c3d4).osz}처럼 해시를 붙인다.
     */
    public static String oszFileName(String artist, String title, String version, ChartHash hash) {
        String name = orUnknown(artist) + " - " + orUnknown(title) + " [" + version + "]";
        if (version.equals(LevelFormatter.UNLISTED)) {
            name += " (" + hash.md5().substring(0, HASH_LENGTH) + ")";
        }
        return sanitize(name) + ".osz";
    }

    /** {@code Artist - Title (Creator) [Version].osu}. osu!가 직접 저장할 때와 같은 형식이다. */
    public static String osuFileName(String artist, String title, String version) {
        String name = orUnknown(artist) + " - " + orUnknown(title) + " (" + OsuWriter.CREATOR + ") [" + version + "]";
        return sanitize(name) + ".osu";
    }

    /** 파일 이름에 쓸 수 없는 문자를 밑줄로 바꾸고, 끝의 공백과 점을 지운다. */
    static String sanitize(String name) {
        StringBuilder result = new StringBuilder(name.length());
        name.codePoints().forEach(c -> result.appendCodePoint(isForbidden(c) ? '_' : c));
        int end = result.length();
        while (end > 0 && (result.charAt(end - 1) == ' ' || result.charAt(end - 1) == '.')) {
            end--;
        }
        return result.substring(0, end);
    }

    private static String orUnknown(String text) {
        return text.isBlank() ? UNKNOWN : text;
    }

    private static boolean isForbidden(int c) {
        return c < 0x20 || FORBIDDEN.indexOf(c) >= 0;
    }
}
