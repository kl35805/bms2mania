package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import io.github.kl35805.bms2mania.audio.Ffmpeg;
import io.github.kl35805.bms2mania.bms.ParseWarning;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.convert.ConversionService;
import io.github.kl35805.bms2mania.library.Library;
import io.github.kl35805.bms2mania.library.LibraryCache;
import io.github.kl35805.bms2mania.library.LibraryScanner;
import io.github.kl35805.bms2mania.library.SearchItem;
import io.github.kl35805.bms2mania.library.SearchService;
import io.github.kl35805.bms2mania.table.TableIndex;
import io.github.kl35805.bms2mania.table.TableSync;

/**
 * 명령줄 실행.
 * <p>
 * GUI 없이 BMS 파일 하나를 변환하거나, 난이도표만 새로 받거나, BMS 폴더를 스캔·검색한다.
 * <ul>
 * <li>{@code <BMS 파일> <출력 폴더>}: 키음을 합친 음원까지 넣어 변환한다. ffmpeg는 PATH에서
 * 찾고, {@code --ffmpeg <경로>}로 바꿀 수 있다. {@code --chart-only}를 주면 음원 없이
 * 채보만 변환한다. 난이도표는 캐시를 쓰고, 캐시가 없는 표만 받는다.
 * {@code --encoding <인코딩>}을 함께 주면 자동 판별 대신 그 인코딩으로 읽는다.</li>
 * <li>{@code --sync <BMS 파일> <출력 폴더>}: 난이도표를 모두 새로 받은 뒤 변환한다. 받지 못한 표는 캐시를
 * 쓴다.</li>
 * <li>{@code --sync}: 난이도표만 새로 받고 끝낸다. 하나라도 받지 못하면 실패로 알린다.</li>
 * <li>{@code --scan <폴더> [<폴더>...]}: 폴더들을 등록 폴더로 보고 스캔해 캐시에 저장한다.</li>
 * <li>{@code --search [<검색어>...]}: 스캔 캐시에서 7키 채보를 찾아 앞부분을 보여 준다.</li>
 * <li>{@code --keysounds <BMS 파일>}: 키음 파일을 찾아 디코딩해 보고 결과를 보여 준다
 * ({@link KeysoundCheck}).
 * {@code --ffmpeg <경로>}로 ffmpeg를 지정하고, {@code --encoding}도 쓸 수 있다.
 * {@code --wav <파일>}을 주면 키음을 합친 음원을 WAV로 저장한다.</li>
 * </ul>
 * 결과는 사람이 읽을 수 있게 출력하고, 성공 여부는 종료 코드로 알린다.
 * 출력 스트림, 난이도표, 스캔 캐시를 인자로 받아 테스트에서 실제 캐시·네트워크 없이 확인할 수 있다.
 */
final class CommandLine {

    /** 성공. */
    static final int OK = 0;
    /** 실패 (파일·폴더가 없거나 읽고 쓰지 못함, 표만 받을 때 받지 못한 표가 있음). */
    static final int FAILED = 1;
    /** 인자가 잘못됨. */
    static final int USAGE = 2;

    /** 표를 새로 받는 옵션. */
    static final String SYNC = "--sync";
    /** BMS 폴더를 스캔하는 옵션. */
    static final String SCAN = "--scan";

    /** 스캔한 채보를 검색하는 옵션. */
    static final String SEARCH = "--search";

    /** 키음을 찾아 디코딩해 보는 옵션. */
    static final String KEYSOUNDS = "--keysounds";

    /** 변환할 때 인코딩을 직접 지정하는 옵션. 뒤에 인코딩 이름이 온다. */
    static final String ENCODING = "--encoding";

    /** ffmpeg 경로를 지정하는 옵션. 뒤에 경로가 온다. 없으면 PATH의 ffmpeg를 쓴다. */
    static final String FFMPEG = "--ffmpeg";

    /** 키음 확인에서 합친 음원을 저장할 WAV 파일을 지정하는 옵션. 뒤에 경로가 온다. */
    static final String WAV = "--wav";

    /** 음원 없이 채보만 변환하는 옵션. */
    static final String CHART_ONLY = "--chart-only";

    /** 검색 결과를 보여 줄 최대 개수. */
    static final int SHOWN_RESULTS = 20;

    private CommandLine() {
    }

    /**
     * 인자 {@code [--sync] [--chart-only] [--ffmpeg <경로>] [--encoding <인코딩>]
     * <BMS 파일> <출력 폴더>}, {@code --sync}, {@code --scan <폴더>...},
     * {@code --search [<검색어>...]},
     * {@code --keysounds [--ffmpeg <경로>] [--encoding <인코딩>] [--wav <파일>]
     * <BMS 파일>}
     * 중 하나를 실행하고 종료 코드를 돌려준다. 옵션의 위치는 어디든 된다.
     * {@code --encoding}과 {@code --ffmpeg}는 변환과 키음 확인에서만,
     * {@code --chart-only}는 변환에서만, {@code --wav}는 키음 확인에서만 쓴다.
     */
    static int run(String[] args, PrintStream out, PrintStream err, TableSync tables, LibraryCache library) {
        List<String> rest = new ArrayList<>(Arrays.asList(args));
        if (!rest.isEmpty() && List.of(ENCODING, FFMPEG, WAV).contains(rest.getLast())) {
            return usage(err); // 옵션 뒤에 값이 없다
        }
        Optional<String> encodingName = takeOption(rest, ENCODING);
        Optional<String> ffmpegPath = takeOption(rest, FFMPEG);
        Optional<String> wavPath = takeOption(rest, WAV);
        boolean chartOnly = rest.remove(CHART_ONLY);
        Optional<TextEncoding> encoding = Optional.empty();
        if (encodingName.isPresent()) {
            String name = encodingName.get();
            encoding = TextEncoding.fromName(name);
            if (encoding.isEmpty()) {
                err.println("알 수 없는 인코딩: " + name + " (" + encodingNames() + " 중 하나)");
                return USAGE;
            }
        }
        args = rest.toArray(String[]::new);
        boolean keysounds = args.length > 0 && args[0].equals(KEYSOUNDS);
        boolean notConverting = args.length > 0 && (args[0].equals(SCAN) || args[0].equals(SEARCH)
                || args.length == 1 && args[0].equals(SYNC));
        boolean converting = !keysounds && !notConverting;
        if ((encoding.isPresent() || ffmpegPath.isPresent()) && notConverting
                || wavPath.isPresent() && !keysounds
                || chartOnly && (!converting || ffmpegPath.isPresent())) {
            return usage(err); // 옵션마다 쓰는 곳이 정해져 있다 (메서드 설명 참고)
        }
        if (ffmpegPath.filter(String::isBlank).isPresent()) {
            return usage(err);
        }
        Ffmpeg ffmpeg = ffmpegPath.map(Ffmpeg::new).orElse(Ffmpeg.ON_PATH);
        if (keysounds) {
            if (args.length != 2 || args[1].startsWith("--") || wavPath.filter(String::isBlank).isPresent()) {
                return usage(err);
            }
            return KeysoundCheck.run(Path.of(args[1]), encoding, ffmpeg, wavPath.map(Path::of), out, err);
        }
        if (args.length > 0 && args[0].equals(SCAN)) {
            return scan(Arrays.copyOfRange(args, 1, args.length), out, err, library);
        }
        if (args.length > 0 && args[0].equals(SEARCH)) {
            return search(Arrays.copyOfRange(args, 1, args.length), out, err, tables, library);
        }
        boolean sync = args.length > 0 && args[0].equals(SYNC);
        String[] files = sync ? Arrays.copyOfRange(args, 1, args.length) : args;
        if (sync && files.length == 0) {
            return syncOnly(out, err, tables);
        }
        if (files.length != 2 || Arrays.stream(files).anyMatch(arg -> arg.startsWith("--"))) {
            return usage(err);
        }
        Path bms = Path.of(files[0]);
        Path outputDir = Path.of(files[1]);
        if (!Files.isRegularFile(bms)) {
            err.println("BMS 파일을 찾을 수 없음: " + bms.toAbsolutePath());
            return FAILED;
        }
        if (!chartOnly) {
            try {
                ffmpeg.version();
            } catch (IOException e) {
                err.println("ffmpeg를 실행할 수 없음: " + ffmpeg.executable() + " (" + e.getMessage() + ")");
                err.println("ffmpeg를 설치하거나 --ffmpeg로 ffmpeg.exe 경로를 지정해 주세요.");
                err.println("음원 없이 채보만 변환하려면 --chart-only를 붙여 주세요.");
                return FAILED;
            }
        }

        List<TableSync.Result> loaded = sync ? tables.syncAll() : tables.loadAll();
        printTables(out, loaded);

        long start = System.nanoTime();
        ConversionService.Result result;
        try {
            TableIndex index = TableSync.index(loaded);
            result = chartOnly
                    ? ConversionService.convertChartOnly(bms, outputDir, index, encoding)
                    : ConversionService.convertWithAudio(bms, outputDir, index, encoding, ffmpeg);
        } catch (IOException e) {
            err.println("변환 실패: " + e);
            return FAILED;
        }

        out.println("변환 완료: " + result.osz().toAbsolutePath());
        out.println("Version: " + result.version());
        out.println("인코딩: " + result.encoding().displayName()
                + (result.encodingDetected() ? " (자동 판별)" : " (직접 지정)"));
        out.println("버린 스크래치 노트: " + result.droppedScratch() + "개");
        ConversionLog.spacing(result.spacing()).ifPresent(out::println);
        printList(out, "분기 선택", result.randomSelections().stream().map(RandomSelection::message).toList());
        printList(out, "파싱 경고", result.parseWarnings().stream().map(ParseWarning::message).toList());
        printList(out, "채보 경고", result.chartWarnings().stream().map(ChartWarning::message).toList());
        out.println(ConversionLog.background(result.background()));
        result.audio().ifPresentOrElse(audio -> ConversionLog.audio(audio).forEach(out::println),
                () -> out.println("음원: 없음 (채보만 변환)"));
        out.println("걸린 시간: " + String.format(Locale.ROOT, "%.1f", (System.nanoTime() - start) / 1e9) + "초");
        return OK;
    }

    private static int usage(PrintStream err) {
        err.println("사용법: bms2mania [--sync] [--chart-only] [--ffmpeg <경로>] [--encoding <인코딩>] <BMS 파일> <출력 폴더>");
        err.println("       bms2mania --sync");
        err.println("       bms2mania --scan <폴더> [<폴더>...]");
        err.println("       bms2mania --search [<검색어>...]");
        err.println("       bms2mania --keysounds [--ffmpeg <경로>] [--encoding <인코딩>] [--wav <파일>] <BMS 파일>");
        err.println("인자가 없으면 GUI를 실행합니다.");
        err.println("--sync: 난이도표를 새로 받습니다. 파일 없이 쓰면 표만 받고 끝냅니다.");
        err.println("--chart-only: 음원 없이 채보만 변환합니다. 지정하지 않으면 ffmpeg로 음원까지 만듭니다.");
        err.println("--ffmpeg: 쓸 ffmpeg의 경로입니다. 지정하지 않으면 PATH의 ffmpeg를 씁니다.");
        err.println("--encoding: 인코딩 자동 판별이 틀렸을 때 직접 지정합니다 (" + encodingNames() + ").");
        err.println("--scan: BMS 폴더들을 스캔해 캐시에 저장합니다. 이번에 준 폴더만 등록 폴더로 남습니다.");
        err.println("--search: 스캔한 7키 채보를 제목·아티스트·표 레벨(예: st12)로 찾습니다.");
        err.println("--keysounds: 키음 파일을 찾아 디코딩해 봅니다.");
        err.println("--wav: --keysounds에서 키음을 합친 음원을 WAV 파일로 저장합니다.");

        return USAGE;
    }

    /**
     * {@code rest}에서 옵션 {@code name}과 그 뒤의 값을 꺼낸다. 옵션이 없으면 빈 값.
     * 뒤에 값이 없으면 빈 문자열을 돌려준다 (예: {@code --ffmpeg --encoding x}에서 x를 인코딩이 가져간 경우).
     */
    private static Optional<String> takeOption(List<String> rest, String name) {
        int at = rest.indexOf(name);
        if (at < 0) {
            return Optional.empty();
        }
        String value = at + 1 < rest.size() ? rest.remove(at + 1) : "";
        rest.remove(at);
        return Optional.of(value);
    }

    /** 쓸 수 있는 인코딩 이름. 예: {@code UTF-8, Shift_JIS, EUC-KR} */
    private static String encodingNames() {
        return Arrays.stream(TextEncoding.values()).map(TextEncoding::displayName).collect(Collectors.joining(", "));
    }

    /**
     * BMS 폴더들을 스캔해 캐시에 저장한다. 바뀌지 않은 파일은 캐시를 쓴다.
     * 폴더가 하나라도 없으면 스캔하지 않고 실패한다. 읽지 못한 파일은 목록으로 보여 주고 성공으로 끝낸다.
     */
    private static int scan(String[] folders, PrintStream out, PrintStream err, LibraryCache cache) {
        if (folders.length == 0 || Arrays.stream(folders).anyMatch(arg -> arg.startsWith("--"))) {
            return usage(err);
        }
        List<Path> roots = new ArrayList<>();
        for (String folder : folders) {
            Path root;
            try {
                root = Path.of(folder);
            } catch (InvalidPathException e) {
                return folderError(err, "폴더 경로가 잘못됨", folder);
            }
            if (!Files.isDirectory(root)) {
                return folderError(err, Files.exists(root) ? "폴더가 아님" : "폴더를 찾을 수 없음", folder);
            }
            roots.add(root);
        }

        Library previous;
        try {
            previous = cache.load();
        } catch (IllegalArgumentException e) {
            err.println("스캔 캐시가 깨져서 처음부터 스캔합니다: " + cache.file());
            previous = Library.empty();
        } catch (IOException e) {
            err.println("스캔 캐시를 읽지 못함: " + e);
            return FAILED;
        }

        long start = System.nanoTime();
        LibraryScanner.Result result;
        try {
            result = LibraryScanner.scan(roots, previous);
            cache.save(result.library());
        } catch (IOException e) {
            err.println("스캔 실패: " + e);
            return FAILED;
        }
        double seconds = (System.nanoTime() - start) / 1e9;

        Library library = result.library();
        printList(out, "스캔한 폴더", library.roots().stream().map(Path::toString).toList());
        out.println("채보: " + library.files().size() + "개 (새로 읽음 " + result.read()
                + ", 캐시 " + result.reused() + ")");
        out.println("7키: " + library.sevenKeyEntries().size() + "개");
        out.println("캐시에서 뺀 파일: " + result.removed() + "개");
        printList(out, "읽지 못한 파일·폴더",
                result.failures().stream().map(failure -> failure.path() + " (" + failure.message() + ")").toList());
        out.println("걸린 시간: " + String.format(Locale.ROOT, "%.1f", seconds) + "초");
        out.println("캐시: " + cache.file().toAbsolutePath());
        return OK;
    }

    /**
     * 스캔 캐시에서 7키 채보를 찾는다. 검색어 여러 개는 공백으로 이어 하나의 검색어로 본다.
     * 표 레벨은 표 캐시를 쓰고, 캐시가 없는 표만 받는다. 결과는 앞 {@value #SHOWN_RESULTS}개만 보여 준다.
     */
    private static int search(String[] words, PrintStream out, PrintStream err, TableSync tables,
            LibraryCache cache) {
        if (Arrays.stream(words).anyMatch(arg -> arg.startsWith("--"))) {
            return usage(err);
        }
        Library library;
        try {
            library = cache.load();
        } catch (IllegalArgumentException e) {
            err.println("스캔 캐시가 깨졌습니다. --scan으로 다시 스캔해 주세요: " + cache.file());
            return FAILED;
        } catch (IOException e) {
            err.println("스캔 캐시를 읽지 못함: " + e);
            return FAILED;
        }
        if (library.roots().isEmpty()) {
            err.println("스캔한 폴더가 없습니다. 먼저 --scan으로 스캔해 주세요.");
            return FAILED;
        }

        List<TableSync.Result> loaded = tables.loadAll();
        printTables(out, loaded);
        SearchService service = new SearchService(library, TableSync.index(loaded));
        String query = String.join(" ", words);
        long start = System.nanoTime();
        List<SearchItem> items = service.search(query);
        double millis = (System.nanoTime() - start) / 1e6;

        out.println("검색어: " + query);
        out.println("결과: " + items.size() + "개 (7키 " + service.size() + "개 중, "
                + String.format(Locale.ROOT, "%.1f", millis) + "ms)");
        for (SearchItem item : items.subList(0, Math.min(SHOWN_RESULTS, items.size()))) {
            out.println("  " + item.version() + " | " + item.entry().title() + " | " + item.entry().artist());
        }
        if (items.size() > SHOWN_RESULTS) {
            out.println("  … 외 " + (items.size() - SHOWN_RESULTS) + "개");
        }
        return OK;
    }

    /**
     * 등록 폴더를 쓸 수 없을 때. 경로에 {@code ?}가 있으면 명령줄 인자가 깨졌을 수 있다고 안내한다.
     * Windows에서 Java는 명령줄 인자를 시스템 코드 페이지로 받아,
     * 그 코드 페이지에 없는 글자가 {@code ?}로 바뀔 수 있다.
     */
    private static int folderError(PrintStream err, String reason, String folder) {
        err.println(reason + ": " + folder);
        if (folder.indexOf('?') >= 0) {
            err.println("경로의 '?'는 명령줄에서 글자가 깨진 것일 수 있습니다. "
                    + "시스템 코드 페이지에 없는 글자(예: 일본어 한자)가 든 폴더는 그 위의 폴더를 지정해 주세요.");
        }
        return FAILED;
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
