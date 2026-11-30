package io.github.kl35805.bms2mania.bms;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * BMS 파일 하나의 내용.
 * <p>
 * 원본 바이트, 채보 식별용 해시, 문자 인코딩, 디코딩한 텍스트를 함께 담는다.
 * 해시는 항상 원본 바이트로 계산하므로, 인코딩을 바꿔 다시 읽어도 해시는 그대로다.
 * 한 번 만들면 바뀌지 않는 불변 객체다.
 */
public final class BmsFile {

    /** 잘못된 바이트를 디코딩했을 때 대신 들어가는 문자(�). */
    private static final char REPLACEMENT_CHARACTER = '\uFFFD';

    private final byte[] bytes;
    private final ChartHash hash;
    private final TextEncoding encoding;
    private final boolean encodingDetected;
    private final String text;

    private BmsFile(byte[] bytes, ChartHash hash, TextEncoding encoding, boolean encodingDetected) {
        this.bytes = bytes;
        this.hash = hash;
        this.encoding = encoding;
        this.encodingDetected = encodingDetected;
        this.text = decode(bytes, encoding);
    }

    /** 파일을 읽고 인코딩을 자동 판별한다. */
    public static BmsFile read(Path path) throws IOException {
        return of(Files.readAllBytes(path));
    }

    /** 바이트로 만들고 인코딩을 자동 판별한다. */
    public static BmsFile of(byte[] bytes) {
        byte[] copy = bytes.clone();
        return new BmsFile(copy, ChartHash.of(copy), EncodingDetector.detect(copy), true);
    }

    /** 바이트로 만들되 인코딩을 직접 지정한다. */
    public static BmsFile of(byte[] bytes, TextEncoding encoding) {
        byte[] copy = bytes.clone();
        return new BmsFile(copy, ChartHash.of(copy), Objects.requireNonNull(encoding), false);
    }

    /** 같은 바이트를 다른 인코딩으로 다시 읽은 새 객체를 돌려준다. 해시는 그대로다. */
    public BmsFile withEncoding(TextEncoding encoding) {
        return new BmsFile(bytes, hash, Objects.requireNonNull(encoding), false);
    }

    /** 원본 바이트의 복사본. */
    public byte[] bytes() {
        return bytes.clone();
    }

    public ChartHash hash() {
        return hash;
    }

    public TextEncoding encoding() {
        return encoding;
    }

    /** 인코딩을 자동 판별했으면 true, 직접 지정했으면 false. */
    public boolean encodingDetected() {
        return encodingDetected;
    }

    /** 디코딩한 텍스트. UTF-8 BOM은 제거되어 있다. */
    public String text() {
        return text;
    }

    /** 디코딩 중 잘못된 바이트가 있어 � 문자로 바뀐 곳이 있으면 true. 인코딩이 틀렸다는 신호다. */
    public boolean hasMalformedText() {
        return text.indexOf(REPLACEMENT_CHARACTER) >= 0;
    }

    private static String decode(byte[] bytes, TextEncoding encoding) {
        int offset = (encoding == TextEncoding.UTF_8 && EncodingDetector.hasUtf8Bom(bytes)) ? 3 : 0;
        return new String(bytes, offset, bytes.length - offset, encoding.charset());
    }

    @Override
    public String toString() {
        return "BmsFile[encoding=" + encoding + ", md5=" + hash.md5() + ", bytes=" + bytes.length + "]";
    }
}
