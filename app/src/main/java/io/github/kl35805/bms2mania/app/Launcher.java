package io.github.kl35805.bms2mania.app;

import javafx.application.Application;

import io.github.kl35805.bms2mania.library.LibraryCache;
import io.github.kl35805.bms2mania.table.HttpTableFetcher;
import io.github.kl35805.bms2mania.table.TableCache;
import io.github.kl35805.bms2mania.table.TableDownloader;
import io.github.kl35805.bms2mania.table.TableSync;

/**
 * 프로그램 시작점.
 * <p>
 * 인자가 없으면 GUI를 띄우고, 인자가 있으면 {@link CommandLine}으로 변환·난이도표 받기·스캔·검색을 하고 종료한다.
 * 명령줄 출력은 {@link ConsoleOutput}으로 한다(Windows 콘솔에서 일본어가 깨지지 않게).
 * <p>
 * {@link Application}을 상속하지 않는 별도 클래스에서 실행해야,
 * JavaFX를 모듈 경로가 아닌 클래스패스에 둔 환경(IDE 실행, 단일 jar 등)에서도
 * "JavaFX runtime components are missing" 오류 없이 시작할 수 있다.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            Application.launch(MainApp.class, args);
            return;
        }
        TableSync tables = new TableSync(new TableDownloader(new HttpTableFetcher()), TableCache.inUserHome());
        int code;
        try (ConsoleOutput console = ConsoleOutput.open()) {
            code = CommandLine.run(args, console.out(), console.err(), tables, LibraryCache.inUserHome());
        }
        System.exit(code);
    }
}
