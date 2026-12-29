package io.github.kl35805.bms2mania.library;

import java.nio.file.Path;
import java.util.List;

/**
 * 등록한 BMS 폴더 목록과 그 아래에서 찾은 채보 파일. 스캔 결과이자 캐시에 저장하는 단위다.
 *
 * @param roots 등록 폴더 (절대 경로, 등록 순서)
 * @param files 채보 파일 (경로 순서)
 */
public record Library(List<Path> roots, List<LibraryFile> files) {

    public Library {
        roots = List.copyOf(roots);
        files = List.copyOf(files);
    }

    /** 아무 폴더도 스캔하지 않은 상태. */
    public static Library empty() {
        return new Library(List.of(), List.of());
    }

    /** 모든 채보 정보. */
    public List<LibraryEntry> entries() {
        return files.stream().map(LibraryFile::entry).toList();
    }

    /** 7키 채보 정보. 목록에는 이것만 올린다. */
    public List<LibraryEntry> sevenKeyEntries() {
        return entries().stream().filter(LibraryEntry::sevenKey).toList();
    }
}
