package io.github.kl35805.bms2mania.bms;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.util.Optional;

/**
 * BMS 파일 바이트의 문자 인코딩을 판별한다.
 * <p>
 * 판별 순서:
 * <ol>
 * <li>UTF-8 BOM이 있으면 UTF-8</li>
 * <li>모든 바이트가 ASCII면 UTF-8 (어떤 인코딩으로 읽어도 결과가 같다)</li>
 * <li>UTF-8로 오류 없이 디코딩되면 UTF-8</li>
 * <li>Shift_JIS와 EUC-KR로 각각 엄격하게 디코딩해서 한쪽만 성공하면 그쪽</li>
 * <li>둘 다 성공하면 글자 종류 점수가 높은 쪽 (같으면 Shift_JIS)</li>
 * <li>둘 다 실패하면 Shift_JIS (BMS에서 가장 흔한 인코딩)</li>
 * </ol>
 * 알려진 한계: 반각 가타카나만으로 된 일본어 제목은 EUC-KR로 오판할 수 있다.
 * 이런 경우를 위해 사용자가 인코딩을 직접 지정할 수 있게 한다.
 */
public final class EncodingDetector {

    /** 표준 완성형(KS X 1001) 한글 2,350자 판별용. 자주 쓰는 한글은 모두 여기에 들어 있다. */
    private static final Charset KS_X_1001 = Charset.forName("EUC-KR");

    private EncodingDetector() {
    }

    /** 바이트의 인코딩을 판별한다. */
    public static TextEncoding detect(byte[] bytes) {
        if (hasUtf8Bom(bytes) || isAscii(bytes) || decodeStrictly(bytes, TextEncoding.UTF_8).isPresent()) {
            return TextEncoding.UTF_8;
        }

        Optional<String> asJapanese = decodeStrictly(bytes, TextEncoding.SHIFT_JIS);
        Optional<String> asKorean = decodeStrictly(bytes, TextEncoding.EUC_KR);

        if (asJapanese.isPresent() && asKorean.isPresent()) {
            return japaneseScore(asJapanese.get()) >= koreanScore(asKorean.get())
                    ? TextEncoding.SHIFT_JIS
                    : TextEncoding.EUC_KR;
        }
        if (asKorean.isPresent()) {
            return TextEncoding.EUC_KR;
        }
        return TextEncoding.SHIFT_JIS; // Shift_JIS만 성공했거나, 둘 다 실패한 경우
    }

    static boolean hasUtf8Bom(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF;
    }

    static boolean isAscii(byte[] bytes) {
        for (byte b : bytes) {
            if (b < 0) { // Java의 byte는 부호가 있어서 0x80 이상은 음수다
                return false;
            }
        }
        return true;
    }

    /** 잘못된 바이트가 하나라도 있으면 실패(빈 Optional)로 처리하는 엄격한 디코딩. */
    static Optional<String> decodeStrictly(byte[] bytes, TextEncoding encoding) {
        try {
            String text = encoding.charset().newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            return Optional.of(text);
        } catch (CharacterCodingException e) {
            return Optional.empty();
        }
    }

    /** 히라가나·가타카나는 가점, 반각 가타카나는 감점. 한국어 바이트를 Shift_JIS로 읽으면 반각 가타카나가 나온다. */
    static int japaneseScore(String text) {
        int score = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isKana(c)) {
                score += 1;
            } else if (isHalfwidthKatakana(c)) {
                score -= 2;
            }
        }
        return score;
    }

    /** 표준 완성형 한글은 가점, 그 밖의 한글은 감점. 일본어 바이트를 CP949로 읽으면 잘 안 쓰는 한글이 나온다. */
    static int koreanScore(String text) {
        CharsetEncoder standard = KS_X_1001.newEncoder(); // 인코더는 상태가 있어서 매번 새로 만든다
        int score = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isHangulSyllable(c)) {
                score += standard.canEncode(c) ? 1 : -2;
            }
        }
        return score;
    }

    private static boolean isKana(char c) {
        return (c >= '\u3040' && c <= '\u309F') // 히라가나
                || (c >= '\u30A0' && c <= '\u30FF'); // 가타카나
    }

    private static boolean isHalfwidthKatakana(char c) {
        return c >= '\uFF61' && c <= '\uFF9F';
    }

    private static boolean isHangulSyllable(char c) {
        return c >= '\uAC00' && c <= '\uD7A3';
    }
}
