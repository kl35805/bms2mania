package io.github.kl35805.bms2mania.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.audio.Ffmpeg;

class FfmpegStatusTest {

    private static final String VERSION = "ffmpeg version 9.1-essentials_build-www.gyan.dev Copyright (c) 2000-2026";

    /** 실행하면 안 되는 경우에 쓴다. */
    private static final FfmpegStatus.Probe NEVER = ffmpeg -> {
        throw new AssertionError("should not run " + ffmpeg);
    };

    @Test
    void usesPathWhenNotConfigured() {
        List<Ffmpeg> probed = new ArrayList<>();

        FfmpegStatus status = FfmpegStatus.check(Optional.empty(), ffmpeg -> {
            probed.add(ffmpeg);
            return VERSION;
        });

        assertEquals(List.of(Ffmpeg.ON_PATH), probed);
        assertTrue(status.ready());
        assertEquals(Optional.of(VERSION), status.version());
        assertEquals("ffmpeg 9.1-essentials_build-www.gyan.dev (PATH)", status.describe());
    }

    @Test
    void usesConfiguredFile(@TempDir Path dir) throws IOException {
        Path file = Files.createFile(dir.resolve("ffmpeg.exe"));

        FfmpegStatus status = FfmpegStatus.check(Optional.of(file), ffmpeg -> VERSION);

        assertTrue(status.ready());
        assertEquals(new Ffmpeg(file.toString()), status.ffmpeg());
        assertEquals("ffmpeg 9.1-essentials_build-www.gyan.dev (" + file + ")", status.describe());
    }

    @Test
    void doesNotRunMissingFile(@TempDir Path dir) {
        Path file = dir.resolve("ffmpeg.exe");

        FfmpegStatus status = FfmpegStatus.check(Optional.of(file), NEVER);

        assertFalse(status.ready());
        assertEquals(Optional.of("파일이 없습니다"), status.problem());
        assertEquals("ffmpeg를 실행할 수 없음: " + file + " (파일이 없습니다)", status.describe());
    }

    @Test
    void doesNotRunFolder(@TempDir Path dir) {
        FfmpegStatus status = FfmpegStatus.check(Optional.of(dir), NEVER);

        assertFalse(status.ready());
        assertEquals(Optional.of("파일이 없습니다"), status.problem());
    }

    @Test
    void reportsFailure() {
        FfmpegStatus status = FfmpegStatus.check(Optional.empty(), ffmpeg -> {
            throw new IOException("Cannot run program \"ffmpeg\"");
        });

        assertFalse(status.ready());
        assertEquals(Optional.empty(), status.version());
        assertEquals("ffmpeg를 실행할 수 없음: ffmpeg (Cannot run program \"ffmpeg\")", status.describe());
    }

    @Test
    void reportsFailureWithoutMessage() {
        FfmpegStatus status = FfmpegStatus.check(Optional.empty(), ffmpeg -> {
            throw new IOException();
        });

        assertEquals(Optional.of("java.io.IOException"), status.problem());
    }

    @Test
    void showsWholeLineForUnknownFormat() {
        FfmpegStatus status = FfmpegStatus.check(Optional.empty(), ffmpeg -> "ffmpeg N-12345-gabcdef");

        assertEquals("ffmpeg N-12345-gabcdef (PATH)", status.describe());
    }

    @Test
    void needsVersionOrProblem() {
        Optional<String> some = Optional.of("x");
        Optional<String> none = Optional.empty();

        assertThrows(IllegalArgumentException.class, () -> new FfmpegStatus(Ffmpeg.ON_PATH, some, some));
        assertThrows(IllegalArgumentException.class, () -> new FfmpegStatus(Ffmpeg.ON_PATH, none, none));
        assertThrows(NullPointerException.class, () -> new FfmpegStatus(null, some, none));
    }
}
