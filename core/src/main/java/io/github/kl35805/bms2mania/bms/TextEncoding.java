package io.github.kl35805.bms2mania.bms;

import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * BMS 파일에서 지원하는 문자 인코딩.
 * <p>
 * Shift_JIS와 EUC-KR은 각각 Windows 확장판(MS932, CP949)을 쓴다.
 * 표준판에 없는 글자(①, ～, 일부 한글 등)가 BMS 제목에 자주 쓰이기 때문이다.
 */
public enum TextEncoding {

    /** UTF-8. 최근 BMS와 이 프로젝트의 출력 파일이 쓴다. */
    UTF_8("UTF-8", "UTF-8"),

    /** Shift_JIS의 Windows 확장판(MS932). 일본에서 만든 BMS 대부분이 쓴다. */
    SHIFT_JIS("windows-31j", "Shift_JIS"),

    /** EUC-KR의 Windows 확장판(CP949). 한국에서 만든 BMS 일부가 쓴다. */
    EUC_KR("x-windows-949", "EUC-KR");

    private final Charset charset;
    private final String displayName;

    TextEncoding(String charsetName, String displayName) {
        this.charset = Charset.forName(charsetName);
        this.displayName = displayName;
    }

    /** 실제 디코딩에 쓰는 Java Charset. */
    public Charset charset() {
        return charset;
    }

    /** 화면에 표시할 이름. */
    public String displayName() {
        return displayName;
    }

    /**
     * 표시 이름으로 찾는다. 대소문자와 {@code -}·{@code _}는 가리지 않는다.
     * 예: {@code utf-8}, {@code SHIFT_JIS}, {@code shift-jis}, {@code euc_kr}
     *
     * @param name 이름
     * @return 찾은 인코딩 (없으면 빈 값)
     */
    public static Optional<TextEncoding> fromName(String name) {
        String wanted = normalize(name);
        return Arrays.stream(values()).filter(encoding -> normalize(encoding.displayName).equals(wanted)).findFirst();
    }

    private static String normalize(String name) {
        return name.strip().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
