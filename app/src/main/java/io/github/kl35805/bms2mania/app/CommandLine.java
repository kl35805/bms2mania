package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import io.github.kl35805.bms2mania.bms.ParseWarning;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.convert.ConversionService;
import io.github.kl35805.bms2mania.table.TableSync;

/**
 * 명령줄 실행.
 * <p>
 * GUI 없이 BMS 파일 하나를 채보만 변환하거나, 난이도표만 새로 받는다.
 * <ul>
 * <li>{@code <BMS 파일> <출력 폴더>}: 난이도표는 캐시를 쓰고, 캐시가 없는 표만 받는다.</li>
 * <li>{@code --sync <BMS 파일> <출력 폴더>}: 난이도표를 모두 새로 받은 뒤 변환한다. 받지 못한 표는 캐시를
 * 쓴다.</li>
 * <li>{@code --sync}: 난이도표만 새로 받고 끝낸다. 하나라도 받지 못하면 실패로 알린다.</li>
 * </ul>
 * 결과는 사람이 읽을 수 있게 출력하고, 성공 여부는 종료 코드로 알린다.
 * 출력 스트림과 난이도표를 인자로 받아 테스트에서 실제 캐시·네트워크 없이 확인할 수 있다.
 */
final class CommandLine {

    /** 성공. */
    static final int OK = 0;
    /** 실패 (파일이 없거나 읽고 쓰지 못함, 표만 받을 때 받지 못한 표가 있음). */
    static final int FAILED = 1;
    /** 인자가 잘못됨. */
    static final int USAGE = 2;

    /** 표를 새로 받는 옵션. */
    static final String SYNC = "--sync";

    private CommandLine() {
    }

    /**
     * 인자 {@code [--sync] <BMS 파일> <출력 폴더>} 또는 {@code --sync}를 실행하고 종료 코드를 돌려준다.
     */
    static int run(String[] args, PrintStream out, PrintStream err, TableSync tables) {
        boolean sync = args.length > 0 && args[0].equals(SYNC);
        String[] files = sync ? Arrays.copyOfRange(args, 1, args.length) : args;
        if (sync && files.length == 0) {
            return syncOnly(out, err, tables);
        }
        if (files.length != 2 || Arrays.stream(files).anyMatch(arg -> arg.startsWith("--"))) {
            err.println("사용법: bms2mania [--sync] <BMS 파일> <출력 폴더>");
            err.println("       bms2mania --sync");
            err.println("인자가 없으면 GUI를 실행합니다.");
            err.println("--sync: 난이도표를 새로 받습니다. 파일 없이 쓰면 표만 받고 끝냅니다.");
            return USAGE;
        }
        Path bms = Path.of(files[0]);
        Path outputDir = Path.of(files[1]);
        if (!Files.isRegularFile(bms)) {
            err.println("BMS 파일을 찾을 수 없음: " + bms.toAbsolutePath());
            return FAILED;
        }

        List<TableSync.Result> loaded = sync ? tables.syncAll() : tables.loadAll();
        printTables(out, loaded);

        ConversionService.Result result;
        try {
            result = ConversionService.convertChartOnly(bms, outputDir, TableSync.index(loaded));
        } catch (IOException e) {
            err.println("변환 실패: " + e);
            return FAILED;
        }

        out.println("변환 완료: " + result.osz().toAbsolutePath());
        out.println("Version: " + result.version());
        out.println("버린 스크래치 노트: " + result.droppedScratch() + "개");
        printList(out, "분기 선택", result.randomSelections().stream().map(RandomSelection::message).toList());
        printList(out, "파싱 경고", result.parseWarnings().stream().map(ParseWarning::message).toList());
        printList(out, "채보 경고", result.chartWarnings().stream().map(ChartWarning::message).toList());
        return OK;
    }

    /** 표만 새로 받는다. 모든 표를 받아 캐시에 저장했을 때만 성공이다. */
    private static int syncOnly(PrintStream out, PrintStream err, TableSync tables) {
        List<TableSync.Result> results = tables.syncAll();
        printTables(out, results);
        boolean allSaved = results.stream()
                .allMatch(result -> result.status() == TableSync.Status.DOWNLOADED && result.error().isEmpty());
        if (!allSaved) {
            err.println("받지 못한 난이도표가 있습니다.");
            return FAILED;
        }
        return OK;
    }

    /** 표마다 한 줄: {@code sl: 캐시 2604개}, 실패 이유가 있으면 괄호 안에. */
    private static void printTables(PrintStream out, List<TableSync.Result> results) {
        out.println("난이도표:");
        for (TableSync.Result result : results) {
            StringBuilder line = new StringBuilder("  " + result.table().symbol() + ": ");
            line.append(switch (result.status()) {
                case DOWNLOADED -> "받음";
                case CACHED -> "캐시";
                case MISSING -> "없음";
            });
            if (result.status() != TableSync.Status.MISSING) {
                line.append(' ').append(result.entries().size()).append('개');
            }
            if (!result.error().isEmpty()) {
                line.append(" (").append(result.error()).append(')');
            }
            out.println(line);
        }
    }

    private static void printList(PrintStream out, String title, List<String> messages) {
        out.println(title + ": " + messages.size() + "개");
        for (String message : messages) {
            out.println("  " + message);
        }
    }
}
