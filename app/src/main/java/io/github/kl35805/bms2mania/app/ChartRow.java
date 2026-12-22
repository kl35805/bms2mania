package io.github.kl35805.bms2mania.app;

import java.util.Comparator;
import java.util.Objects;

import io.github.kl35805.bms2mania.library.LibraryEntry;
import io.github.kl35805.bms2mania.library.SearchItem;

/**
 * 검색 목록 한 줄에 보일 글자. JavaFX와 떼어 두어 화면 없이 테스트한다.
 *
 * @param item       검색 결과
 * @param title      제목 (비어 있으면 파일 이름)
 * @param artist     아티스트
 * @param level      {@code #PLAYLEVEL}
 * @param tableLevel 표 레벨 (변환했을 때의 Version과 같음)
 */
record ChartRow(SearchItem item, String title, String artist, String level, String tableLevel) {

    /**
     * 목록 정렬 순서. 숫자 부분은 숫자 크기로 비교하고(st9 → st10 → st12), 영문 대소문자는 가리지 않는다.
     */
    static final Comparator<String> ORDER = ChartRow::compareNatural;

    ChartRow {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(artist, "artist");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(tableLevel, "tableLevel");
    }

    static ChartRow of(SearchItem item) {
        LibraryEntry entry = item.entry();
        String title = entry.title().isBlank() ? entry.path().getFileName().toString() : entry.title();
        return new ChartRow(item, title, entry.artist(), entry.playLevel(), item.version());
    }

    private static int compareNatural(String a, String b) {
        int i = 0;
        int j = 0;
        while (i < a.length() && j < b.length()) {
            if (isDigit(a.charAt(i)) && isDigit(b.charAt(j))) {
                int startA = i;
                int startB = j;
                while (i < a.length() && isDigit(a.charAt(i))) {
                    i++;
                }
                while (j < b.length() && isDigit(b.charAt(j))) {
                    j++;
                }
                int compared = compareNumbers(a.substring(startA, i), b.substring(startB, j));
                if (compared != 0) {
                    return compared;
                }
            } else {
                int compared = Character.compare(Character.toLowerCase(a.charAt(i)),
                        Character.toLowerCase(b.charAt(j)));
                if (compared != 0) {
                    return compared;
                }
                i++;
                j++;
            }
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }

    /** 자릿수가 많은 숫자도 넘치지 않게 글자로 비교한다. 앞의 0은 무시한다. */
    private static int compareNumbers(String a, String b) {
        String x = a.replaceFirst("^0+(?=.)", "");
        String y = b.replaceFirst("^0+(?=.)", "");
        int compared = Integer.compare(x.length(), y.length());
        return compared != 0 ? compared : x.compareTo(y);
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
