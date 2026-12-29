package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

/**
 * ffmpeg 실행 파일. 동봉하지 않으므로 사용자가 지정한 경로나 PATH에 있는 ffmpeg를 쓴다.
 * <p>
 * 라이브러리로 링크하지 않고 별도 프로세스로 실행한다. 데이터는 표준 출력으로 받는다.
 *
 * @param executable 실행 파일 경로, 또는 PATH에서 찾을 이름
 */
public record Ffmpeg(String executable) {

    /** PATH에 있는 ffmpeg. */
    public static final Ffmpeg ON_PATH = new Ffmpeg("ffmpeg");

    public Ffmpeg {
        Objects.requireNonNull(executable, "executable");
        if (executable.isBlank()) {
            throw new IllegalArgumentException("executable is blank");
        }
    }

    /**
     * {@code ffmpeg -version}의 첫 줄. 예:
     * {@code ffmpeg version 9.1-essentials_build-www.gyan.dev …}
     *
     * @throws IOException 실행하지 못했거나 실패했을 때
     */
    public String version() throws IOException {
        String output = new String(run(List.of("-version")), StandardCharsets.UTF_8);
        String first = output.lines().findFirst().orElse("");
        if (!first.startsWith("ffmpeg")) {
            throw new IOException("not ffmpeg: " + executable + " (" + first + ")");
        }
        return first;
    }

    /**
     * 인자를 주어 실행하고 표준 출력을 모두 돌려준다. 표준 입력은 쓰지 않는다.
     *
     * @throws IOException 실행하지 못했거나 0이 아닌 종료 코드로 끝났을 때 (표준 오류의 마지막 줄을 담는다)
     */
    byte[] run(List<String> args) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(executable);
        command.addAll(args);
        Process process = new ProcessBuilder(command).start();
        process.getOutputStream().close();
        // 표준 오류를 다른 스레드에서 따로 읽어야, 오류가 많을 때 버퍼가 차서 멈추지 않는다
        FutureTask<byte[]> errors = new FutureTask<>(() -> readAll(process.getErrorStream()));
        Thread.ofVirtual().start(errors);
        byte[] output;
        try (InputStream in = process.getInputStream()) {
            output = in.readAllBytes();
        }
        try {
            int exit = process.waitFor();
            String message = new String(errors.get(), StandardCharsets.UTF_8).strip();
            if (exit != 0) {
                String last = message.lines().reduce((first, second) -> second).orElse("");
                throw new IOException("ffmpeg failed (exit " + exit + "): " + last);
            }
        } catch (InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        } catch (ExecutionException e) {
            throw new IOException("could not read ffmpeg errors", e.getCause());
        }
        return output;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        try (in) {
            return in.readAllBytes();
        }
    }
}
