package io.github.kl35805.bms2mania.library;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableEntry;
import io.github.kl35805.bms2mania.table.TableIndex;

class SearchServiceTest {

    private static LibraryFile file(String name, String title, String artist, boolean sevenKey) {
        LibraryEntry entry = new LibraryEntry(Path.of("bms", name), ChartHash.of(name.getBytes()), title, artist,
                "", sevenKey, List.of());
        return new LibraryFile(entry, 0, 0);
    }

    private static TableEntry level(String name, String level) {
        return new TableEntry(ChartHash.of(name.getBytes()).md5(), null, level, "", "");
    }

    /** BIG LOVE 3개(표 레벨 다름), 薄雲, 표에 없는 Moon, 5키 하나. */
    private static SearchService service() {
        Library library = new Library(List.of(Path.of("bms")), List.of(
                file("heartful", "BIG LOVE [HEARTFUL]", "Alkome", true),
                file("heartless", "BIG LOVE [HEARTLESS]", "Alkome", true),
                file("mini", "BIG LOVE [mini jacks]", "Alkome", true),
                file("usugumo", "薄雲 [六角形的+]", "薄荷堂 龍", true),
                file("moon", "Moon", "Artist", true),
                file("five", "BIG LOVE [5KEYS]", "Alkome", false)));
        TableIndex index = TableIndex.of(Map.of(
                BuiltInTable.STELLA, List.of(level("heartful", "3"), level("usugumo", "7")),
                BuiltInTable.DYSTOPIA, List.of(level("heartless", "4"), level("usugumo", "2")),
                BuiltInTable.DELAYJOY, List.of(level("heartful", "3")),
                BuiltInTable.SATELLITE, List.of(level("mini", "11"), level("five", "1"))));
        return new SearchService(library, index);
    }

    private static List<String> titles(List<SearchItem> items) {
        return items.stream().map(item -> item.entry().title()).toList();
    }

    @Test
    void emptyQueryListsAllSevenKeyChartsInTitleOrder() {
        SearchService service = service();

        assertEquals(5, service.size());
        assertEquals(List.of("BIG LOVE [HEARTFUL]", "BIG LOVE [HEARTLESS]", "BIG LOVE [mini jacks]", "Moon",
                "薄雲 [六角形的+]"), titles(service.search("")));
    }

    @Test
    void attachesLevelsAndVersion() {
        SearchItem heartful = service().search("heartful").get(0);

        assertEquals("st3 · dl3", heartful.version());
        assertEquals("Unlisted", service().search("moon").get(0).version());
    }

    @Test
    void matchesTitleOrArtistByContainment() {
        assertEquals(3, service().search("love").size());
        assertEquals(3, service().search("alko").size());
        assertEquals(List.of("薄雲 [六角形的+]"), titles(service().search("薄荷")));
    }

    @Test
    void allWordsMustMatch() {
        assertEquals(List.of("BIG LOVE [HEARTFUL]"), titles(service().search("big love st3")));
        assertEquals(List.of(), titles(service().search("big love st7")));
    }

    @Test
    void levelMustMatchExactly() {
        assertEquals(List.of("薄雲 [六角形的+]"), titles(service().search("st7")));
        assertEquals(List.of("BIG LOVE [mini jacks]"), titles(service().search("sl11")));
        assertEquals(List.of(), titles(service().search("sl1"))); // sl11에 걸리지 않고, 5키 sl1은 목록에 없음
    }

    @Test
    void tableSymbolListsWholeTable() {
        assertEquals(List.of("BIG LOVE [HEARTFUL]", "薄雲 [六角形的+]"), titles(service().search("st")));
        assertEquals(List.of("BIG LOVE [HEARTLESS]", "薄雲 [六角形的+]"), titles(service().search("dy")));
    }

    @Test
    void levelWordsDoNotSearchText() {
        // "st"는 Moon의 아티스트 "Artist"에도 들어 있지만 표 기호로만 본다
        assertEquals(List.of("BIG LOVE [HEARTFUL]", "薄雲 [六角形的+]"), titles(service().search("ST")));
        // 표 기호는 목록에 그 표의 채보가 없어도 레벨 단어다
        assertEquals(List.of(), titles(service().search("oj")));
    }

    @Test
    void otherWordsSearchTextEvenIfTheyLookLikeLevels() {
        // st9는 목록 어디에도 없는 레벨이라 글자로 찾는다
        Library library = new Library(List.of(), List.of(file("x", "Burst9", "A", true)));

        assertEquals(1, new SearchService(library, TableIndex.of(Map.of())).search("st9").size());
    }

    @Test
    void spacedWordLevelIsOneLevel() {
        Library library = new Library(List.of(), List.of(
                file("easy", "Easy Song", "A", true),
                file("master", "Hard Song", "A", true),
                file("titled", "BEGINNER", "B", true)));
        TableIndex index = TableIndex.of(Map.of(
                BuiltInTable.DELAYJOY, List.of(level("easy", "dl BEGINNER"), level("master", "dl DELAYMASTER"))));
        SearchService service = new SearchService(library, index);

        assertEquals(List.of("Easy Song"), titles(service.search("dl BEGINNER")));
        assertEquals(List.of("Easy Song"), titles(service.search("dlbeginner")));
        assertEquals(List.of("Hard Song"), titles(service.search("song dl delaymaster")));
        // 기호 없이 쓰면 글자로 찾는다
        assertEquals(List.of("BEGINNER"), titles(service.search("beginner")));
        // 목록에 없는 레벨은 붙이지 않는다: dl(표 전체) + 글자 "normal"
        assertEquals(List.of(), titles(service.search("dl normal")));
    }

    @Test
    void tablesInQueryInOrder() {
        SearchService service = service();

        assertEquals(List.of(BuiltInTable.DELAYJOY), service.tables("dl"));
        assertEquals(List.of(BuiltInTable.DELAYJOY, BuiltInTable.STELLA), service.tables("dl3 big st dl"));
        assertEquals(List.of(BuiltInTable.DYSTOPIA), service.tables("ＤＹ"));
        // 글자 단어(목록에 없는 st9), unlisted, 빈 검색어는 표가 아니다
        assertEquals(List.of(), service.tables("st9 big love"));
        assertEquals(List.of(), service.tables("unlisted"));
        assertEquals(List.of(), service.tables(""));
    }

    @Test
    void tablesInQueryWithSpacedLevel() {
        Library library = new Library(List.of(), List.of(file("easy", "Easy Song", "A", true)));
        TableIndex index = TableIndex.of(Map.of(BuiltInTable.DELAYJOY, List.of(level("easy", "dl BEGINNER"))));

        assertEquals(List.of(BuiltInTable.DELAYJOY), new SearchService(library, index).tables("dl beginner"));
    }

    @Test
    void numberAfterSymbolIsNotJoined() {
        // "dl 3"은 dl3이 아니라 dl 표 전체 + 글자 "3"
        assertEquals(List.of(), titles(service().search("dl 3")));
        assertEquals(List.of("BIG LOVE [HEARTFUL]"), titles(service().search("dl3")));
    }

    @Test
    void unlistedFindsChartsInNoTable() {
        assertEquals(List.of("Moon"), titles(service().search("unlisted")));
    }

    @Test
    void ignoresCaseAndWidth() {
        assertEquals(3, service().search("ＢＩＧ").size());
        assertEquals(List.of("BIG LOVE [HEARTFUL]"), titles(service().search("ST3 Heartful")));
        assertEquals(List.of("薄雲 [六角形的+]"), titles(service().search("六角形的＋")));
    }

    @Test
    void wordDoesNotSpanTitleAndArtist() {
        // 제목 끝 "]"와 아티스트 앞 "A"를 이어 붙인 글자로는 찾지 못한다
        assertEquals(List.of(), titles(service().search("]alkome")));
    }

    @Test
    void sortsByArtistAndPathWhenTitlesAreSame() {
        Library library = new Library(List.of(), List.of(
                file("c", "Same", "B", true), file("b", "Same", "A", true), file("a", "Same", "A", true)));
        SearchService service = new SearchService(library, TableIndex.of(Map.of()));

        assertEquals(List.of(Path.of("bms", "a"), Path.of("bms", "b"), Path.of("bms", "c")),
                service.search("same").stream().map(item -> item.entry().path()).toList());
    }
}
