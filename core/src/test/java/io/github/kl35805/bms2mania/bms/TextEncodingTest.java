package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class TextEncodingTest {

    @Test
    void shiftJisRoundTripsJapanese() {
        String text = "東方ボーカル①";
        byte[] bytes = text.getBytes(TextEncoding.SHIFT_JIS.charset());

        assertEquals(text, new String(bytes, TextEncoding.SHIFT_JIS.charset()));
    }

    @Test
    void eucKrRoundTripsKorean() {
        String text = "한글 제목 똠방각하";
        byte[] bytes = text.getBytes(TextEncoding.EUC_KR.charset());

        assertEquals(text, new String(bytes, TextEncoding.EUC_KR.charset()));
    }

    @Test
    void findsByNameIgnoringCaseAndSeparator() {
        assertEquals(Optional.of(TextEncoding.UTF_8), TextEncoding.fromName("utf-8"));
        assertEquals(Optional.of(TextEncoding.SHIFT_JIS), TextEncoding.fromName("SHIFT_JIS"));
        assertEquals(Optional.of(TextEncoding.SHIFT_JIS), TextEncoding.fromName("shift-jis"));
        assertEquals(Optional.of(TextEncoding.EUC_KR), TextEncoding.fromName(" euc_kr "));
    }

    @Test
    void unknownNameFindsNothing() {
        assertEquals(Optional.empty(), TextEncoding.fromName("sjis"));
        assertEquals(Optional.empty(), TextEncoding.fromName(""));
    }
}
