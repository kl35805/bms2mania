package io.github.kl35805.bms2mania.app;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 명령줄 출력 스트림.
 * <p>
 * Windows 콘솔은 출력 코드 페이지(한국어 Windows는 949)로 글자를 받아, 거기에
 * 없는 글자(예: {@code ・}, {@code ー}, {@code 黒})가 {@code ?}로 바뀐다.
 * 출력이 콘솔이면 코드 페이지를 UTF-8(65001)로 바꾸고 UTF-8로 쓴다.
 * 끝나면(Ctrl+C 포함) 원래 코드 페이지로 돌린다.
 * 파일·파이프로 보낼 때나 Windows가 아닐 때는 {@link System#out},
 * {@link System#err}를 그대로 쓴다.
 */
final class ConsoleOutput implements AutoCloseable {

    /** UTF-8 코드 페이지 번호. */
    static final int UTF_8 = 65001;

    /** 콘솔 출력 코드 페이지 읽기·바꾸기. 테스트에서 가짜로 바꿀 수 있다. */
    interface CodePage {

        /** 지금 코드 페이지. 읽지 못하면 0이다. */
        int get();

        /** 코드 페이지를 바꾸고 성공 여부를 돌려준다. */
        boolean set(int codePage);
    }

    private final PrintStream out;
    private final PrintStream err;
    private final Runnable restore;

    private ConsoleOutput(PrintStream out, PrintStream err, Runnable restore) {
        this.out = out;
        this.err = err;
        this.restore = restore;
    }

    /**
     * 이 프로세스의 출력에 맞는 스트림을 연다. Windows 콘솔이면 코드 페이지를
     * UTF-8로 바꾸고, 끝날 때 되돌리는 종료 훅을 등록한다.
     */
    static ConsoleOutput open() {
        if (!System.getProperty("os.name", "").startsWith("Windows") || System.console() == null
                || !System.console().isTerminal()) {
            return system();
        }
        CodePage codePage;
        try {
            codePage = windowsCodePage();
        } catch (RuntimeException | LinkageError e) {
            return system(); // 바꾸지 못해도 출력은 해야 한다
        }
        ConsoleOutput console = open(codePage, new FileOutputStream(FileDescriptor.out),
                new FileOutputStream(FileDescriptor.err));
        Runtime.getRuntime().addShutdownHook(new Thread(console::close));
        return console;
    }

    /**
     * 코드 페이지를 UTF-8로 바꿀 수 있으면 {@code out}, {@code err}에 UTF-8로
     * 쓰는 스트림을, 아니면 {@link System#out}, {@link System#err}를 준다.
     */
    static ConsoleOutput open(CodePage codePage, OutputStream out, OutputStream err) {
        int previous = codePage.get();
        if (previous == 0) {
            return system();
        }
        Runnable restore = () -> {
        };
        if (previous != UTF_8) {
            if (!codePage.set(UTF_8)) {
                return system();
            }
            restore = () -> codePage.set(previous);
        }
        return new ConsoleOutput(new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), once(restore));
    }

    private static ConsoleOutput system() {
        return new ConsoleOutput(System.out, System.err, () -> {
        });
    }

    private static Runnable once(Runnable action) {
        AtomicBoolean done = new AtomicBoolean();
        return () -> {
            if (done.compareAndSet(false, true)) {
                action.run();
            }
        };
    }

    PrintStream out() {
        return out;
    }

    PrintStream err() {
        return err;
    }

    /** 스트림을 비우고 코드 페이지를 되돌린다. 여러 번 불러도 한 번만 되돌린다. */
    @Override
    public void close() {
        out.flush();
        err.flush();
        restore.run();
    }

    /** Windows의 콘솔 출력 코드 페이지. Windows가 아니면 실패한다. */
    static CodePage windowsCodePage() {
        return WindowsCodePage.load();
    }

    /** kernel32의 {@code GetConsoleOutputCP}, {@code SetConsoleOutputCP}. */
    private static final class WindowsCodePage implements CodePage {

        private final MethodHandle get;
        private final MethodHandle set;

        private WindowsCodePage(MethodHandle get, MethodHandle set) {
            this.get = get;
            this.set = set;
        }

        @SuppressWarnings("restricted") // 실행 옵션 --enable-native-access로 허용한다
        static WindowsCodePage load() {
            Linker linker = Linker.nativeLinker();
            SymbolLookup kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global());
            MethodHandle get = linker.downcallHandle(kernel32.findOrThrow("GetConsoleOutputCP"),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT));
            MethodHandle set = linker.downcallHandle(kernel32.findOrThrow("SetConsoleOutputCP"),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
            return new WindowsCodePage(get, set);
        }

        @Override
        public int get() {
            try {
                return (int) get.invokeExact();
            } catch (Throwable e) {
                return 0;
            }
        }

        @Override
        public boolean set(int codePage) {
            try {
                return (int) set.invokeExact(codePage) != 0;
            } catch (Throwable e) {
                return false;
            }
        }
    }
}
