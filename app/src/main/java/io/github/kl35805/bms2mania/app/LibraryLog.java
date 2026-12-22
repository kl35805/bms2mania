package io.github.kl35805.bms2mania.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.kl35805.bms2mania.library.Library;
import io.github.kl35805.bms2mania.library.LibraryScanner;
import io.github.kl35805.bms2mania.table.TableSync;

/** 스캔 결과와 난이도표 상태를 로그 줄로 만든다. JavaFX와 떼어 두어 화면 없이 테스트한다. */
final class LibraryLog {

    /** 읽지 못한 파일·폴더를 로그에 보여 줄 최대 개수. */
    static final int SHOWN_FAILURES = 10;

    private LibraryLog() {
    }

    /** 스캔 결과. 없는 폴더와 읽지 못한 파일은 따로 줄을 나눠 보여 준다. */
    static List<String> scan(LibraryScanner.Result result, double seconds) {
        Library library = result.library();
        List<String> lines = new ArrayList<>();
        lines.add("스캔 완료: 채보 " + library.files().size() + "개, 7키 " + library.sevenKeyEntries().size()
                + "개 (새로 읽음 " + result.read() + ", 재사용 " + result.reused() + ", "
                + String.format(Locale.ROOT, "%.1f", seconds) + "초)");
        if (result.removed() > 0) {
            lines.add("목록에서 뺀 파일: " + result.removed() + "개 (지워졌거나 등록에서 뺀 폴더)");
        }
        for (Path folder : result.missing()) {
            lines.add("없는 폴더라 건너뜀: " + folder);
        }
        if (!result.missing().isEmpty()) {
            lines.add("건너뛴 폴더의 채보 " + result.kept() + "개는 이전 결과를 그대로 두었습니다.");
        }
        List<LibraryScanner.Failure> failures = result.failures();
        if (!failures.isEmpty()) {
            lines.add("읽지 못한 파일·폴더: " + failures.size() + "개");
            failures.stream().limit(SHOWN_FAILURES)
                    .forEach(failure -> lines.add("  " + failure.path() + " (" + failure.message() + ")"));
            if (failures.size() > SHOWN_FAILURES) {
                lines.add("  … 외 " + (failures.size() - SHOWN_FAILURES) + "개");
            }
        }
        return lines;
    }

    /** 난이도표: 한 줄에 모든 표. 받지 못한 표가 있으면 안내를 덧붙인다. */
    static List<String> tables(List<TableSync.Result> results) {
        List<String> parts = new ArrayList<>();
        for (TableSync.Result result : results) {
            String part = result.table().symbol() + " " + switch (result.status()) {
                case DOWNLOADED -> "받음 " + result.entries().size() + "개";
                case CACHED -> "캐시 " + result.entries().size() + "개";
                case MISSING -> "없음";
            };
            if (!result.error().isEmpty()) {
                part += " (" + result.error() + ")";
            }
            parts.add(part);
        }
        List<String> lines = new ArrayList<>();
        lines.add("난이도표: " + String.join(", ", parts));
        if (results.stream().anyMatch(result -> result.status() == TableSync.Status.MISSING)) {
            lines.add("받지 못한 난이도표가 있어 그 표의 레벨은 목록에 나오지 않습니다.");
        }
        return lines;
    }
}
