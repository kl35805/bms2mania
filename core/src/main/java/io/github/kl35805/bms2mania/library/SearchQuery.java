package io.github.kl35805.bms2mania.library;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 해석한 검색어.
 * <p>
 * 검색어를 공백으로 나눈 단어 목록이다. 단어는 {@link #normalize(String)}로 정규화해 둔다.
 * 해석과 일치 판정({@link SearchService})을 나눠 두어, 나중에 OR나 레벨 범위 같은 문법을 넣을 때
 * 해석 쪽만 바꾸면 되게 한다.
 *
 * @param words 정규화한 단어 (모두 맞아야 함, 비어 있으면 전체)
 */
public record SearchQuery(List<String> words) {

    public SearchQuery {
        words = List.copyOf(words);
    }

    /** 검색어를 해석한다. 공백만 있으면 빈 검색어. */
    public static SearchQuery parse(String text) {
        String normalized = normalize(text).strip();
        if (normalized.isEmpty()) {
            return new SearchQuery(List.of());
        }
        return new SearchQuery(Arrays.asList(normalized.split("\\s+")));
    }

    /**
     * 비교용 정규화: 유니코드 NFKC 후 소문자.
     * 전각·반각(예: {@code ＢＩＧ}, 반각 {@code ｱ})과 대소문자 차이를 없앤다.
     */
    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    /** 단어가 없으면 모든 채보가 맞는다. */
    public boolean isEmpty() {
        return words.isEmpty();
    }
}
