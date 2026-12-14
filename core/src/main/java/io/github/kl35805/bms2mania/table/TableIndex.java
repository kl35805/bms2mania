package io.github.kl35805.bms2mania.table;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.kl35805.bms2mania.bms.ChartHash;

/**
 * 채보 해시로 표 레벨을 찾는 색인.
 * <p>
 * MD5와 SHA-256 중 어느 쪽으로든 찾는다. 결과는 {@link BuiltInTable} 순서이고,
 * 한 표에 같은 채보가 여러 번 있으면 먼저 나온 항목을 쓴다.
 */
public final class TableIndex {

    private final Map<String, Map<BuiltInTable, String>> levels = new HashMap<>();

    private TableIndex() {
    }

    /** 표별 항목으로 색인을 만든다. 표에서 제외할 레벨의 항목은 넣지 않는다. */
    public static TableIndex of(Map<BuiltInTable, List<TableEntry>> tables) {
        TableIndex index = new TableIndex();
        tables.forEach((table, entries) -> {
            for (TableEntry entry : entries) {
                table.level(entry.level()).ifPresent(level -> {
                    index.put(entry.md5(), table, level);
                    index.put(entry.sha256(), table, level);
                });
            }
        });
        return index;
    }

    private void put(String hash, BuiltInTable table, String level) {
        if (hash != null) {
            levels.computeIfAbsent(hash, h -> new EnumMap<>(BuiltInTable.class)).putIfAbsent(table, level);
        }
    }

    /** 채보의 표 레벨 목록 (표 순서). 어느 표에도 없으면 빈 목록. */
    public List<TableLevel> levels(ChartHash hash) {
        Map<BuiltInTable, String> found = new EnumMap<>(BuiltInTable.class);
        for (String key : List.of(hash.md5(), hash.sha256())) {
            levels.getOrDefault(key, Map.of()).forEach(found::putIfAbsent);
        }
        List<TableLevel> result = new ArrayList<>();
        found.forEach((table, level) -> result.add(new TableLevel(table, level)));
        return result;
    }
}
