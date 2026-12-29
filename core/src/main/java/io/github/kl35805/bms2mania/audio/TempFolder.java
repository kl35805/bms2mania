package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * ffmpeg와 파일을 주고받을 임시 폴더. 닫으면 안의 파일과 함께 지운다.
 * 지우지 못해도 결과와는 상관없으므로 넘어가고, 남은 파일은 OS의 임시 폴더 정리에 맡긴다.
 */
final class TempFolder implements AutoCloseable {

    private final Path path;

    private TempFolder(Path path) {
        this.path = path;
    }

    /** OS의 임시 폴더 안에 새로 만든다. */
    static TempFolder create() throws IOException {
        return new TempFolder(Files.createTempDirectory("bms2mania-"));
    }

    Path path() {
        return path;
    }

    @Override
    public void close() {
        try (Stream<Path> paths = Files.walk(path)) {
            paths.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
        } catch (IOException | UncheckedIOException e) {
            // 지우지 못한 파일은 그대로 둔다
        }
    }
}
