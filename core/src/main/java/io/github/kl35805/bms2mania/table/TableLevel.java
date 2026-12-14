package io.github.kl35805.bms2mania.table;

import java.util.Objects;

/**
 * 채보 하나가 어떤 표에서 받은 레벨.
 *
 * @param table 표
 * @param level 레벨 (공백 없음, 예: {@code "12"})
 */
public record TableLevel(BuiltInTable table, String level) {

    public TableLevel {
        Objects.requireNonNull(table);
        Objects.requireNonNull(level);
    }

    /** 기호와 레벨을 붙인 표기 (예: {@code st12}). */
    public String text() {
        return table.symbol() + level;
    }
}
