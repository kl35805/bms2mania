package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

class ConsoleOutputTest {

    /** 코드 페이지를 바꾼 기록을 남기는 가짜 콘솔. */
    private static final class FakeCodePage implements ConsoleOutput.CodePage {

        private int current;
        private final boolean settable;
        private final List<Integer> sets = new ArrayList<>();

        FakeCodePage(int current, boolean settable) {
            this.current = current;
            this.settable = settable;
        }

        @Override
        public int get() {
            return current;
        }

        @Override
        public boolean set(int codePage) {
            sets.add(codePage);
            if (settable) {
                current = codePage;
            }
            return settable;
        }
    }

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @Test
    void switchesToUtf8AndRestoresOnce() {
        FakeCodePage codePage = new FakeCodePage(949, true);

        ConsoleOutput console = ConsoleOutput.open(codePage, out, err);
        assertEquals(ConsoleOutput.UTF_8, codePage.get());
        console.out().print("カラフル・サウンズ・ポート 黒");
        console.err().print("ー");
        console.close();
        console.close();

        assertArrayEquals("カラフル・サウンズ・ポート 黒".getBytes(StandardCharsets.UTF_8), out.toByteArray());
        assertArrayEquals("ー".getBytes(StandardCharsets.UTF_8), err.toByteArray());
        assertEquals(List.of(ConsoleOutput.UTF_8, 949), codePage.sets);
        assertEquals(949, codePage.get());
    }

    @Test
    void keepsUtf8Console() {
        FakeCodePage codePage = new FakeCodePage(ConsoleOutput.UTF_8, true);

        ConsoleOutput console = ConsoleOutput.open(codePage, out, err);
        console.out().print("黒");
        console.close();

        assertArrayEquals("黒".getBytes(StandardCharsets.UTF_8), out.toByteArray());
        assertTrue(codePage.sets.isEmpty());
    }

    @Test
    void usesSystemStreamsWhenCodePageCannotChange() {
        FakeCodePage codePage = new FakeCodePage(949, false);

        ConsoleOutput console = ConsoleOutput.open(codePage, out, err);
        console.close();

        assertSame(System.out, console.out());
        assertSame(System.err, console.err());
        assertEquals(List.of(ConsoleOutput.UTF_8), codePage.sets); // 실패했으니 되돌리지 않는다
    }

    @Test
    void usesSystemStreamsWhenCodePageUnknown() {
        FakeCodePage codePage = new FakeCodePage(0, true); // 콘솔이 없으면 0

        ConsoleOutput console = ConsoleOutput.open(codePage, out, err);

        assertSame(System.out, console.out());
        assertTrue(codePage.sets.isEmpty());
    }

    @Test
    void usesSystemStreamsWithoutTerminal() {
        ConsoleOutput console = ConsoleOutput.open(); // 테스트의 출력은 콘솔이 아니다

        assertSame(System.out, console.out());
        assertSame(System.err, console.err());
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void readsWindowsCodePage() {
        int codePage = ConsoleOutput.windowsCodePage().get(); // 콘솔이 없으면 0

        assertTrue(codePage >= 0);
    }
}
