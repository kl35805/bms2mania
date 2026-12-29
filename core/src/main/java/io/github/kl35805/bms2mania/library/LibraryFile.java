package io.github.kl35805.bms2mania.library;

import java.nio.file.Path;
import java.util.Objects;

/**
 * 스캔한 채보 파일 하나: 채보 정보와, 다시 스캔할 때 바뀌었는지 비교할 크기·수정 시각.
 *
 * @param entry    채보 정보
 * @param size     파일 크기 (바이트)
 * @param modified 수정 시각 (1970-01-01 UTC부터 밀리초)
 */
public record LibraryFile(LibraryEntry entry, long size, long modified) {

    public LibraryFile {
        Objects.requireNonNull(entry, "entry");
    }

    /** 파일 경로. */
    public Path path() {
        return entry.path();
    }

    /** 크기와 수정 시각이 모두 같으면 바뀌지 않은 파일로 본다. */
    public boolean unchanged(long size, long modified) {
        return this.size == size && this.modified == modified;
    }
}
