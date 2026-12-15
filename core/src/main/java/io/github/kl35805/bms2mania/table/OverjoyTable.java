package io.github.kl35805.bms2mania.table;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 통합 오버조이 표 (구 오버조이, 오버조이, 제3기 오버조이).
 * <p>
 * 세 버전 모두 갱신이 끝나서, 내려받지 않고 함께 넣은 파일을 읽는다.
 * 파일은 {@code scripts/merge_overjoy.py}로 만든다.
 */
public final class OverjoyTable {

    /** 이 클래스와 같은 패키지에 있는 표 파일. */
    static final String RESOURCE = "overjoy.json";

    private OverjoyTable() {
    }

    /** 표 항목을 읽는다. */
    public static List<TableEntry> entries() {
        try (InputStream in = OverjoyTable.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("missing resource: " + RESOURCE);
            }
            return TableParser.parseData(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
