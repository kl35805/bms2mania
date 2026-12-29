package io.github.kl35805.bms2mania.library;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.LevelFormatter;
import io.github.kl35805.bms2mania.table.TableIndex;
import io.github.kl35805.bms2mania.table.TableLevel;

/**
 * 스캔한 7키 채보를 제목·아티스트·난이도표 레벨로 찾는다.
 * <p>
 * 검색어의 단어가 모두 맞아야 결과에 넣는다. 단어는 두 종류다.
 * <ul>
 * <li><b>레벨 단어</b>: 목록에 있는 표 레벨({@code st12}), 표 기호({@code st}),
 * {@code unlisted}.
 * 채보의 표 레벨과 정확히 같을 때만 맞는다. {@code st1}은 {@code st12}에 맞지 않고,
 * {@code st}는 Stella에 있는 채보 전체지만 제목·아티스트의 "st"(예: Artist)에는 맞지 않는다.
 * 화면처럼 띄어 쓴 레벨({@code dl beginner})은 붙여서({@code dlbeginner}) 본다.</li>
 * <li><b>글자 단어</b>: 그 밖의 단어. 제목이나 아티스트에 들어 있으면 맞는다.</li>
 * </ul>
 * 비교는 {@link SearchQuery#normalize(String)}로 정규화해서 하므로 대소문자와 전각·반각을 가리지 않는다.
 * 결과는 제목, 아티스트, 경로 순이다.
 * <p>
 * 매 입력마다 검색해도 되도록 채보마다 비교할 글자를 미리 만들어 둔다.
 */
public final class SearchService {

    private static final String UNLISTED = SearchQuery.normalize(LevelFormatter.UNLISTED);

    /** 정규화한 표 기호. */
    private static final Set<String> SYMBOLS = symbols();

    /**
     * 채보 하나와 미리 정규화해 둔 비교 대상: 제목·아티스트 글자와 레벨 단어.
     * {@code text}는 "제목\n아티스트"라서 정렬 기준(제목 → 아티스트)으로도 쓴다.
     */
    private record Target(SearchItem item, String text, Set<String> levelWords) {
    }

    private final List<Target> targets;

    /** 목록 전체의 레벨 단어. 검색어 단어가 여기 있으면 레벨로만 비교한다. */
    private final Set<String> levelWords;

    /** 스캔 결과에서 7키 채보만 골라 표 레벨을 붙인다. */
    public SearchService(Library library, TableIndex index) {
        targets = library.sevenKeyEntries().stream()
                .map(entry -> target(new SearchItem(entry, index.levels(entry.hash()))))
                .sorted(Comparator.comparing(Target::text).thenComparing(target -> target.item().entry().path()))
                .toList();
        Set<String> words = new HashSet<>(List.of(UNLISTED));
        words.addAll(SYMBOLS);
        targets.forEach(target -> words.addAll(target.levelWords()));
        levelWords = Set.copyOf(words);
    }

    private static Target target(SearchItem item) {
        // 단어에는 공백이 없으므로 줄바꿈으로 이으면 제목과 아티스트에 걸친 일치가 생기지 않는다
        String text = SearchQuery.normalize(item.entry().title() + "\n" + item.entry().artist());
        Set<String> words = new HashSet<>();
        for (TableLevel level : item.levels()) {
            words.add(SearchQuery.normalize(level.tag()));
            words.add(SearchQuery.normalize(level.table().symbol()));
        }
        if (item.levels().isEmpty()) {
            words.add(UNLISTED);
        }
        return new Target(item, text, Set.copyOf(words));
    }

    /** 검색 대상인 7키 채보 수. */
    public int size() {
        return targets.size();
    }

    /** 검색어를 해석해 찾는다. */
    public List<SearchItem> search(String query) {
        return search(SearchQuery.parse(query));
    }

    /** 단어가 모두 맞는 채보. 빈 검색어면 전체. */
    public List<SearchItem> search(SearchQuery query) {
        List<String> words = joinSpacedLevels(query.words());
        return targets.stream()
                .filter(target -> words.stream().allMatch(word -> matches(target, word)))
                .map(Target::item)
                .toList();
    }

    /**
     * 검색어에 나온 표. 레벨 단어인 표 기호({@code dl})와 표 레벨({@code dl12})만 센다.
     * 검색어에 나온 순서이고 같은 표는 한 번만 넣는다. 목록을 그 표의 레벨 순서로 정렬할 때 쓴다.
     */
    public List<BuiltInTable> tables(String query) {
        Set<BuiltInTable> tables = new LinkedHashSet<>();
        for (String word : joinSpacedLevels(SearchQuery.parse(query).words())) {
            if (!levelWords.contains(word)) {
                continue;
            }
            for (BuiltInTable table : BuiltInTable.values()) {
                if (word.startsWith(SearchQuery.normalize(table.symbol()))) {
                    tables.add(table);
                }
            }
        }
        return List.copyOf(tables);
    }

    /**
     * 화면처럼 띄어 쓴 레벨(예: {@code dl beginner})을 한 단어({@code dlbeginner})로 붙인다.
     * 앞 단어가 표 기호이고, 뒤 단어가 영문자로 시작하며, 붙인 말이 레벨 단어일 때만 붙인다.
     * 그래서 {@code dl 12}는 붙이지 않고 지금처럼 두 단어로 찾는다.
     */
    private List<String> joinSpacedLevels(List<String> words) {
        List<String> joined = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            String word = words.get(i);
            String next = i + 1 < words.size() ? words.get(i + 1) : "";
            if (SYMBOLS.contains(word) && TableLevel.startsWithLetter(next) && levelWords.contains(word + next)) {
                joined.add(word + next);
                i++;
            } else {
                joined.add(word);
            }
        }
        return joined;
    }

    private static Set<String> symbols() {
        Set<String> symbols = new HashSet<>();
        for (BuiltInTable table : BuiltInTable.values()) {
            symbols.add(SearchQuery.normalize(table.symbol()));
        }
        return Set.copyOf(symbols);
    }

    private boolean matches(Target target, String word) {
        if (levelWords.contains(word)) {
            return target.levelWords().contains(word);
        }
        return target.text().contains(word);
    }
}
