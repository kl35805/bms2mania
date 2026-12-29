package io.github.kl35805.bms2mania.table;

import java.math.BigInteger;
import java.net.URI;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 기본으로 쓰는 난이도표. 선언 순서가 Version에 레벨을 적는 순서다.
 * <p>
 * 기호는 각 표 header의 {@code symbol}을 쓰지 않고 알파벳 2글자로 고정한다.
 * <p>
 * 여기 없는 표(예: 제1발광 ★)는 의도적으로 넣지 않았다. 필요하면 나중에 추가할 수 있다.
 * <p>
 * 페이지 주소가 있는 표는 동기화로 받는다. Overjoy는 레포에 포함한 파일({@link OverjoyTable})을 쓴다.
 */
public enum BuiltInTable {

    /** Satellite. */
    SATELLITE("sl", "https://stellabms.xyz/sl/table.html"),
    /** Stella. */
    STELLA("st", "https://stellabms.xyz/st/table.html"),
    /** Dystopia. */
    DYSTOPIA("dy", "https://monibms.github.io/Dystopia/dystopia.html"),
    /**
     * Delayjoy.
     * <p>
     * 레벨 앞에 {@code dl}이 붙어 있고({@code dl12}, {@code dl BEGINNER}),
     * sub 표 항목과 레벨이 정해지지 않은 항목({@code 保留}, {@code 査定中})이 섞여 있다.
     * <p>
     * 레벨 순서는 표처럼 {@code BEGINNER}, 숫자({@code -2} … {@code 12}),
     * {@code DELAYMASTER}다.
     */
    DELAYJOY("dl", "https://lets-go-time-hell.github.io/Delay-joy-table/") {
        @Override
        public Optional<String> level(String raw) {
            if (raw.startsWith("sub") || UNDECIDED.contains(raw)) {
                return Optional.empty();
            }
            return super.level(raw.startsWith("dl") ? raw.substring(2) : raw);
        }

        @Override
        int group(String level) {
            return level.equals("BEGINNER") ? BEFORE_NUMBERS : super.group(level);
        }
    },
    /** Overjoy (구 오버조이, 오버조이, 제3기 오버조이 통합). */
    OVERJOY("oj", null);

    private static final Set<String> UNDECIDED = Set.of("保留", "査定中");

    private static final Pattern NUMBER = Pattern.compile("-?\\d+");

    /** 레벨 순서의 묶음: 숫자보다 앞, 숫자, 숫자보다 뒤. */
    static final int BEFORE_NUMBERS = 0;
    static final int NUMBERS = 1;
    static final int AFTER_NUMBERS = 2;

    private final String symbol;
    private final URI page;

    BuiltInTable(String symbol, String page) {
        this.symbol = symbol;
        this.page = page == null ? null : URI.create(page);
    }

    /** 표 기호 (예: {@code st}). */
    public String symbol() {
        return symbol;
    }

    /** 표 페이지 주소. 동기화하지 않는 표(Overjoy)면 빈 값. */
    public Optional<URI> page() {
        return Optional.ofNullable(page);
    }

    /**
     * 표에 적힌 레벨을 Version에 쓸 레벨로 바꾼다. 공백은 지운다(Tags가 공백으로 나뉘므로).
     * 표에서 제외할 항목이면 빈 값.
     */
    public Optional<String> level(String raw) {
        String level = raw.replaceAll("\\s+", "");
        return level.isEmpty() ? Optional.empty() : Optional.of(level);
    }

    /**
     * 이 표 안에서 레벨 두 개의 순서. {@link #level(String)}로 바꾼 레벨을 받는다.
     * 숫자 레벨은 크기 순(음수 포함)이다. 숫자가 아닌 레벨({@code ？}, {@code 鷺} 등)은
     * 숫자 뒤에 글자 순으로 둔다. 표마다 숫자 앞에 둘 레벨을 정할 수 있다.
     */
    public int compareLevels(String a, String b) {
        int compared = Integer.compare(group(a), group(b));
        if (compared != 0) {
            return compared;
        }
        if (group(a) == NUMBERS) {
            return new BigInteger(a).compareTo(new BigInteger(b));
        }
        return a.compareTo(b);
    }

    /** 레벨이 속한 묶음. 표마다 바꿀 수 있다. */
    int group(String level) {
        return NUMBER.matcher(level).matches() ? NUMBERS : AFTER_NUMBERS;
    }
}
