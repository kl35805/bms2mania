package io.github.kl35805.bms2mania.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class SearchQueryTest {

    @Test
    void splitsWordsOnWhitespace() {
        assertEquals(List.of("big", "love", "st3"), SearchQuery.parse("  BIG\tlove   st3 ").words());
    }

    @Test
    void blankQueryIsEmpty() {
        assertTrue(SearchQuery.parse("").isEmpty());
        assertTrue(SearchQuery.parse(" \u3000 ").isEmpty()); // 전각 공백도 공백
        assertFalse(SearchQuery.parse("a").isEmpty());
    }

    @Test
    void normalizesCaseAndWidth() {
        assertEquals("big love", SearchQuery.normalize("ＢＩＧ ＬＯＶＥ"));
        assertEquals("アイ", SearchQuery.normalize("ｱｲ"));
        assertEquals("st12", SearchQuery.normalize("ST１２"));
        assertEquals("薄雲 [六角形的+]", SearchQuery.normalize("薄雲 [六角形的＋]"));
    }
}
