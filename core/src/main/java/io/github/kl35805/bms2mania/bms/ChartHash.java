package io.github.kl35805.bms2mania.bms;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 채보 식별용 해시.
 * <p>
 * BMS 난이도표는 파일 원본 바이트의 MD5 또는 SHA-256으로 채보를 식별한다.
 * 인코딩을 바꾸거나 줄바꿈이 바뀌면 다른 채보가 되므로, 반드시 디코딩 전 바이트로 계산한다.
 *
 * @param md5    MD5 해시 (소문자 16진수 32자)
 * @param sha256 SHA-256 해시 (소문자 16진수 64자)
 */
public record ChartHash(String md5, String sha256) {

    /** 원본 바이트로 두 해시를 계산한다. */
    public static ChartHash of(byte[] bytes) {
        return new ChartHash(hex("MD5", bytes), hex("SHA-256", bytes));
    }

    private static String hex(String algorithm, byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            // MD5와 SHA-256은 모든 Java 구현이 반드시 제공하는 알고리즘이라 실제로는 일어나지 않는다
            throw new IllegalStateException(algorithm + " is not available", e);
        }
    }
}
