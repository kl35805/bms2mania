package io.github.kl35805.bms2mania.table;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 채보 하나가 어떤 표에서 받은 레벨.
 *
 * @param table 표
 * @param level 레벨 (공백 없음, 예: {@code "12"}, {@code "BEGINNER"})
 */
public record TableLevel(BuiltInTable table, String level) {

    /** 표 순서(sl → st → dy → dl → oj), 그다음 표 안의 레벨 순서. */
    public static final Comparator<TableLevel> ORDER = TableLevel::compare;

    /**
     * 채보 하나의 표 레벨 목록끼리의 순서. 앞에서부터 {@link #ORDER}로 비교하고,
     * 앞부분이 같으면 짧은 쪽이 먼저다. 어느 표에도 없는 채보(빈 목록)는 맨 뒤다.
     */
    public static final Comparator<List<TableLevel>> LIST_ORDER = TableLevel::compareLists;

    public TableLevel {
        Objects.requireNonNull(table);
        Objects.requireNonNull(level);
    }

    /**
     * Version과 화면에 쓰는 표기. 예: {@code st12}, {@code dl BEGINNER}.
     * 레벨이 영문자로 시작하면 난이도표처럼 기호 뒤에 한 칸 띄운다.
     */
    public String text() {
        return startsWithLetter(level) ? table.symbol() + " " + level : tag();
    }

    /**
     * 공백 없는 표기. osu! Tags와 검색 단어에 쓴다.
     * 예: {@code st12}, {@code dlBEGINNER}.
     */
    public String tag() {
        return table.symbol() + level;
    }

    /**
     * 정한 표의 레벨을 먼저 비교하는 목록 순서. 예: {@code dl}로 검색했을 때
     * {@code sl8 · dl-2}보다 {@code sl9 · dl BEGINNER}가 먼저다.
     * 정한 표에 레벨이 없는 채보는 그 표에서 뒤다. 정한 표끼리 같으면 {@link #LIST_ORDER}로 비교한다.
     *
     * @param first 먼저 비교할 표 (앞의 표부터)
     */
    public static Comparator<List<TableLevel>> listOrder(List<BuiltInTable> first) {
        Comparator<List<TableLevel>> order = (a, b) -> 0;
        for (BuiltInTable table : first) {
            Comparator<String> levels = Comparator.nullsLast(table::compareLevels);
            order = order.thenComparing(list -> levelIn(list, table), levels);
        }
        return order.thenComparing(LIST_ORDER);
    }

    /** 목록에서 그 표의 레벨. 없으면 {@code null}. */
    private static String levelIn(List<TableLevel> levels, BuiltInTable table) {
        return levels.stream().filter(level -> level.table() == table).map(TableLevel::level).findFirst()
                .orElse(null);
    }

    private static int compare(TableLevel a, TableLevel b) {
        int compared = a.table().compareTo(b.table());
        return compared != 0 ? compared : a.table().compareLevels(a.level(), b.level());
    }

    private static int compareLists(List<TableLevel> a, List<TableLevel> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return Boolean.compare(a.isEmpty(), b.isEmpty());
        }
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) {
            int compared = ORDER.compare(a.get(i), b.get(i));
            if (compared != 0) {
                return compared;
            }
        }
        return Integer.compare(a.size(), b.size());
    }

    /** 영문자(A–Z, a–z)로 시작하는지. {@code ？}·{@code 鷺} 같은 레벨은 띄우지 않는다. */
    public static boolean startsWithLetter(String text) {
        if (text.isEmpty()) {
            return false;
        }
        char first = text.charAt(0);
        return first >= 'A' && first <= 'Z' || first >= 'a' && first <= 'z';
    }
}
