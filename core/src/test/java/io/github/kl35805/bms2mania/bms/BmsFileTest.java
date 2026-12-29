package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BmsFileTest {

    private static final String JAPANESE = "#TITLE 東方ボーカル\r\n#ARTIST あいう\r\n";
    private static final String KOREAN = "#TITLE 한글 제목\r\n#ARTIST 작곡가\r\n";

    private static byte[] bytes(String text, TextEncoding encoding) {
        return text.getBytes(encoding.charset());
    }

    @Test
    void detectsEncodingAndDecodesText() {
        BmsFile file = BmsFile.of(bytes(JAPANESE, TextEncoding.SHIFT_JIS));

        assertEquals(TextEncoding.SHIFT_JIS, file.encoding());
        assertTrue(file.encodingDetected());
        assertEquals(JAPANESE, file.text());
        assertFalse(file.hasMalformedText());
    }

    @Test
    void hashIsComputedFromRawBytes() {
        byte[] raw = bytes(JAPANESE, TextEncoding.SHIFT_JIS);

        assertEquals(ChartHash.of(raw), BmsFile.of(raw).hash());
    }

    @Test
    void withEncodingKeepsHashAndChangesText() {
        BmsFile korean = BmsFile.of(bytes(KOREAN, TextEncoding.EUC_KR));
        BmsFile forcedJapanese = korean.withEncoding(TextEncoding.SHIFT_JIS);

        assertEquals(korean.hash(), forcedJapanese.hash());
        assertNotEquals(korean.text(), forcedJapanese.text());
        assertEquals(TextEncoding.SHIFT_JIS, forcedJapanese.encoding());
        assertFalse(forcedJapanese.encodingDetected());
    }

    @Test
    void stripsUtf8BomFromText() {
        byte[] body = bytes("#TITLE 東方\n", TextEncoding.UTF_8);
        byte[] withBom = new byte[body.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(body, 0, withBom, 3, body.length);

        BmsFile file = BmsFile.of(withBom);

        assertEquals("#TITLE 東方\n", file.text());
        assertEquals(ChartHash.of(withBom), file.hash()); // 해시는 BOM을 포함한 원본 기준
    }

    @Test
    void reportsMalformedTextForWrongEncoding() {
        BmsFile file = BmsFile.of(bytes(KOREAN, TextEncoding.EUC_KR), TextEncoding.UTF_8);

        assertTrue(file.hasMalformedText());
    }

    @Test
    void copiesBytesDefensively() {
        byte[] raw = bytes(JAPANESE, TextEncoding.SHIFT_JIS);
        BmsFile file = BmsFile.of(raw);

        raw[0] = 'X'; // 넘겨준 배열을 바꿔도
        file.bytes()[1] = 'Y'; // 돌려받은 배열을 바꿔도

        assertEquals('#', file.bytes()[0]); // 내부는 그대로다
        assertEquals('T', file.bytes()[1]);
    }

    @Test
    void readsFromFile(@TempDir Path dir) throws IOException {
        Path chart = dir.resolve("chart.bme");
        Files.write(chart, bytes(KOREAN, TextEncoding.EUC_KR));

        BmsFile file = BmsFile.read(chart);

        assertEquals(TextEncoding.EUC_KR, file.encoding());
        assertEquals(KOREAN, file.text());
    }
}
