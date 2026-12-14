package io.github.kl35805.bms2mania.table;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 표 레벨을 osu! Version·Tags 문자열로 만든다.
 * <ul>
 * <li>Version: {@code st7 · dy2}. 구분자는 가운뎃점(U+00B7)이라 파일 이름에도 그대로 쓸 수 있다.</li>
 * <li>Tags: {@code st7 dy2}. osu!에서 레벨 하나씩 검색할 수 있게 공백으로 나눈다.</li>
 * </ul>
 * 어느 표에도 없으면 Version은 {@value #UNLISTED}, Tags는 빈 문자열이다.
 */
public final class LevelFormatter {

    /** 어느 표에도 없는 채보의 Version. */
    public static final String UNLISTED = "Unlisted";

    /** Version의 레벨 구분자. 가운뎃점(U+00B7) 앞뒤에 공백. */
    static final String SEPARATOR = " \u00B7 ";

    private LevelFormatter() {
    }

    /** osu! Version. */
    public static String version(List<TableLevel> levels) {
        return levels.isEmpty() ? UNLISTED : join(levels, SEPARATOR);
    }

    /** osu! Tags. */
    public static String tags(List<TableLevel> levels) {
        return join(levels, " ");
    }

    private static String join(List<TableLevel> levels, String separator) {
        return levels.stream().map(TableLevel::text).collect(Collectors.joining(separator));
    }
}
