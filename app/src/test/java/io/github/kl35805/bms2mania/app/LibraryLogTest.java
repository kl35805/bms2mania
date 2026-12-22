package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.kl35805.bms2mania.library.Library;
import io.github.kl35805.bms2mania.library.LibraryScanner;
import io.github.kl35805.bms2mania.table.BuiltInTable;
import io.github.kl35805.bms2mania.table.TableEntry;
import io.github.kl35805.bms2mania.table.TableSync;

class LibraryLogTest {

    @Test
    void scanShowsCountsAndTime() {
        LibraryScanner.Result result = new LibraryScanner.Result(Library.empty(), 3, 5, 0, 0, List.of(), List.of());

        assertEquals(List.of("스캔 완료: 채보 0개, 7키 0개 (새로 읽음 3, 재사용 5, 4.0초)"),
                LibraryLog.scan(result, 3.96));
    }

    @Test
    void scanShowsRemovedMissingAndFailures() {
        List<LibraryScanner.Failure> failures = new ArrayList<>();
        for (int i = 0; i < LibraryLog.SHOWN_FAILURES + 2; i++) {
            failures.add(new LibraryScanner.Failure(Path.of("f" + i + ".bms"), "locked"));
        }
        Path gone = Path.of("外付け");
        LibraryScanner.Result result = new LibraryScanner.Result(Library.empty(), 0, 0, 7, 2, List.of(gone),
                failures);

        List<String> lines = LibraryLog.scan(result, 1);

        assertEquals("목록에서 뺀 파일: 2개 (지워졌거나 등록에서 뺀 폴더)", lines.get(1));
        assertEquals("없는 폴더라 건너뜀: " + gone, lines.get(2));
        assertEquals("건너뛴 폴더의 채보 7개는 이전 결과를 그대로 두었습니다.", lines.get(3));
        assertEquals("읽지 못한 파일·폴더: 12개", lines.get(4));
        assertEquals("  f0.bms (locked)", lines.get(5));
        assertEquals("  … 외 2개", lines.get(lines.size() - 1));
        assertEquals(6 + LibraryLog.SHOWN_FAILURES, lines.size());
    }

    @Test
    void tablesShowStatusInOneLine() {
        TableEntry entry = new TableEntry("0".repeat(32), null, "12", "", "");
        List<TableSync.Result> results = List.of(
                new TableSync.Result(BuiltInTable.SATELLITE, TableSync.Status.CACHED, List.of(entry, entry), ""),
                new TableSync.Result(BuiltInTable.STELLA, TableSync.Status.DOWNLOADED, List.of(entry), ""));

        assertEquals(List.of("난이도표: sl 캐시 2개, st 받음 1개"), LibraryLog.tables(results));
    }

    @Test
    void tablesExplainMissingOnes() {
        List<TableSync.Result> results = List.of(
                new TableSync.Result(BuiltInTable.DYSTOPIA, TableSync.Status.MISSING, List.of(), "offline"));

        assertEquals(List.of("난이도표: dy 없음 (offline)",
                "받지 못한 난이도표가 있어 그 표의 레벨은 목록에 나오지 않습니다."), LibraryLog.tables(results));
    }
}
