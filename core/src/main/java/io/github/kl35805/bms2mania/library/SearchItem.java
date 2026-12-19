package io.github.kl35805.bms2mania.library;

import java.util.List;
import java.util.Objects;

import io.github.kl35805.bms2mania.table.LevelFormatter;
import io.github.kl35805.bms2mania.table.TableLevel;

/**
 * 검색 결과 한 줄: 채보 정보와 난이도표 레벨.
 *
 * @param entry  채보 정보
 * @param levels 표 레벨 (표 순서, 어느 표에도 없으면 빈 목록)
 */
public record SearchItem(LibraryEntry entry, List<TableLevel> levels) {

    public SearchItem {
        Objects.requireNonNull(entry, "entry");
        levels = List.copyOf(levels);
    }

    /**
     * 목록에 보일 표 레벨. 변환했을 때의 Version과 같다 (예: {@code st7 · dy2}, {@code Unlisted}).
     */
    public String version() {
        return LevelFormatter.version(levels);
    }
}
