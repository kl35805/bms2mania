package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class ChartHashTest {

    @Test
    void hashesEmptyInput() {
        ChartHash hash = ChartHash.of(new byte[0]);

        assertEquals("d41d8cd98f00b204e9800998ecf8427e", hash.md5());
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", hash.sha256());
    }

    @Test
    void hashesKnownText() {
        ChartHash hash = ChartHash.of("abc".getBytes(StandardCharsets.US_ASCII));

        assertEquals("900150983cd24fb0d6963f7d28e17f72", hash.md5());
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash.sha256());
    }

    @Test
    void sameTextInDifferentEncodingsHasDifferentHash() {
        String title = "#TITLE 東方\r\n";
        ChartHash sjis = ChartHash.of(title.getBytes(TextEncoding.SHIFT_JIS.charset()));
        ChartHash utf8 = ChartHash.of(title.getBytes(TextEncoding.UTF_8.charset()));

        assertNotEquals(sjis, utf8);
    }

    @Test
    void lineEndingChangesHash() {
        ChartHash crlf = ChartHash.of("#TITLE A\r\n".getBytes(StandardCharsets.US_ASCII));
        ChartHash lf = ChartHash.of("#TITLE A\n".getBytes(StandardCharsets.US_ASCII));

        assertNotEquals(crlf, lf);
    }
}
