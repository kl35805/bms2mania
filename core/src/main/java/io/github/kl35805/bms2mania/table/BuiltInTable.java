package io.github.kl35805.bms2mania.table;

import java.util.Optional;
import java.util.Set;

/**
 * 기본으로 쓰는 난이도표. 선언 순서가 Version에 레벨을 적는 순서다.
 * <p>
 * 기호는 각 표 header의 {@code symbol}을 쓰지 않고 알파벳 2글자로 고정한다.
 * <p>
 * 여기 없는 표(예: 제1발광 ★)는 의도적으로 넣지 않았다. 필요하면 나중에 추가할 수 있다.
 */
public enum BuiltInTable {

    /** Satellite. */
    SATELLITE("sl"),
    /** Stella. */
    STELLA("st"),
    /** Dystopia. */
    DYSTOPIA("dy"),
    /**
     * Delayjoy.
     * <p>
     * 레벨 앞에 {@code dl}이 붙어 있고({@code dl12}, {@code dl BEGINNER}),
     * sub 표 항목과 레벨이 정해지지 않은 항목({@code 保留}, {@code 査定中})이 섞여 있다.
     */
    DELAYJOY("dl") {
        @Override
        public Optional<String> level(String raw) {
            if (raw.startsWith("sub") || UNDECIDED.contains(raw)) {
                return Optional.empty();
            }
            return super.level(raw.startsWith("dl") ? raw.substring(2) : raw);
        }
    },
    /** Overjoy (구 오버조이, 오버조이, 제3기 오버조이 통합). */
    OVERJOY("oj");

    private static final Set<String> UNDECIDED = Set.of("保留", "査定中");

    private final String symbol;

    BuiltInTable(String symbol) {
        this.symbol = symbol;
    }

    /** 표 기호 (예: {@code st}). */
    public String symbol() {
        return symbol;
    }

    /**
     * 표에 적힌 레벨을 Version에 쓸 레벨로 바꾼다. 공백은 지운다(Tags가 공백으로 나뉘므로).
     * 표에서 제외할 항목이면 빈 값.
     */
    public Optional<String> level(String raw) {
        String level = raw.replaceAll("\\s+", "");
        return level.isEmpty() ? Optional.empty() : Optional.of(level);
    }
}
