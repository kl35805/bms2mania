package io.github.kl35805.bms2mania.bms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EncodingDetectorTest {

    private static byte[] bytes(String text, TextEncoding encoding) {
        return text.getBytes(encoding.charset());
    }

    @Test
    void asciiIsUtf8() {
        byte[] input = bytes("#TITLE ABC\r\n#00111:01020304\r\n", TextEncoding.UTF_8);

        assertEquals(TextEncoding.UTF_8, EncodingDetector.detect(input));
    }

    @Test
    void detectsUtf8WithBom() {
        byte[] body = bytes("#TITLE 東方\n", TextEncoding.UTF_8);
        byte[] input = new byte[body.length + 3];
        input[0] = (byte) 0xEF;
        input[1] = (byte) 0xBB;
        input[2] = (byte) 0xBF;
        System.arraycopy(body, 0, input, 3, body.length);

        assertEquals(TextEncoding.UTF_8, EncodingDetector.detect(input));
    }

    @Test
    void detectsUtf8Japanese() {
        assertEquals(TextEncoding.UTF_8, EncodingDetector.detect(bytes("#TITLE 東方ボーカル\n", TextEncoding.UTF_8)));
    }

    @Test
    void detectsUtf8Korean() {
        assertEquals(TextEncoding.UTF_8, EncodingDetector.detect(bytes("#TITLE 한글 제목\n", TextEncoding.UTF_8)));
    }

    @Test
    void detectsShiftJisJapanese() {
        byte[] input = bytes("#TITLE 東方ボーカル\r\n#ARTIST あいう\r\n", TextEncoding.SHIFT_JIS);

        assertEquals(TextEncoding.SHIFT_JIS, EncodingDetector.detect(input));
    }

    @Test
    void detectsShiftJisKanjiOnly() {
        // 한자만 있으면 EUC-KR로도 읽히지만, 확장 한글이 나와서 한국어 점수가 낮다
        byte[] input = bytes("#TITLE 東方紅魔郷\r\n", TextEncoding.SHIFT_JIS);

        assertEquals(TextEncoding.SHIFT_JIS, EncodingDetector.detect(input));
    }

    @Test
    void detectsShiftJisWindowsExtensionCharacters() {
        assertEquals(TextEncoding.SHIFT_JIS, EncodingDetector.detect(bytes("#TITLE 曲①～\r\n", TextEncoding.SHIFT_JIS)));
    }

    @Test
    void detectsEucKrKorean() {
        byte[] input = bytes("#TITLE 한글 제목\r\n#ARTIST 작곡가\r\n", TextEncoding.EUC_KR);

        assertEquals(TextEncoding.EUC_KR, EncodingDetector.detect(input));
    }

    @Test
    void detectsKoreanThatAlsoDecodesAsShiftJis() {
        byte[] input = bytes("#TITLE 가나다\r\n", TextEncoding.EUC_KR);

        // 전제: 이 바이트는 Shift_JIS로도 오류 없이 읽힌다 (반각 가타카나가 된다)
        assertTrue(EncodingDetector.decodeStrictly(input, TextEncoding.SHIFT_JIS).isPresent());
        assertEquals(TextEncoding.EUC_KR, EncodingDetector.detect(input));
    }

    @Test
    void fallsBackToShiftJisWhenNothingDecodes() {
        byte[] input = { 0x23, (byte) 0xFF, (byte) 0xFF };

        assertEquals(TextEncoding.SHIFT_JIS, EncodingDetector.detect(input));
    }
}
