package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

import io.github.kl35805.bms2mania.audio.Ffmpeg;

/**
 * ffmpeg 검사 결과.
 * <p>
 * 설정에 경로가 있으면 그 파일을, 없으면 PATH의 ffmpeg를 {@code -version}으로
 * 실행해 본다. 화면과 떼어 두어 테스트한다.
 *
 * @param ffmpeg  검사한 ffmpeg
 * @param version {@code ffmpeg -version}의 첫 줄 (실행하지 못했으면 빈 값)
 * @param problem 실행하지 못한 까닭 (실행했으면 빈 값)
 */
record FfmpegStatus(Ffmpeg ffmpeg, Optional<String> version, Optional<String> problem) {

    /** ffmpeg를 실행하지 못했을 때 보일 안내. */
    static final String HINT = "ffmpeg를 설치하거나 [설정]에서 ffmpeg.exe 경로를 지정해 주세요. "
            + "음원 없이 변환하려면 \"채보만 변환\"을 켜세요.";

    private static final String VERSION_PREFIX = "ffmpeg version ";

    /** ffmpeg의 버전을 알아낸다. 테스트에서 실제 ffmpeg 없이 바꿔 끼운다. */
    @FunctionalInterface
    interface Probe {

        String version(Ffmpeg ffmpeg) throws IOException;
    }

    FfmpegStatus {
        Objects.requireNonNull(ffmpeg, "ffmpeg");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(problem, "problem");
        if (version.isPresent() == problem.isPresent()) {
            throw new IllegalArgumentException("exactly one of version and problem is required");
        }
    }

    /** 설정의 ffmpeg 경로를 검사한다. 비어 있으면 PATH의 ffmpeg를 검사한다. */
    static FfmpegStatus check(Optional<Path> configured) {
        return check(configured, Ffmpeg::version);
    }

    static FfmpegStatus check(Optional<Path> configured, Probe probe) {
        Ffmpeg ffmpeg = configured.map(path -> new Ffmpeg(path.toString())).orElse(Ffmpeg.ON_PATH);
        // 없는 파일이나 폴더는 실행해 보지 않는다
        if (configured.isPresent() && !Files.isRegularFile(configured.get())) {
            return failed(ffmpeg, "파일이 없습니다");
        }
        try {
            return new FfmpegStatus(ffmpeg, Optional.of(probe.version(ffmpeg)), Optional.empty());
        } catch (IOException e) {
            return failed(ffmpeg, Objects.requireNonNullElse(e.getMessage(), e.toString()));
        }
    }

    private static FfmpegStatus failed(Ffmpeg ffmpeg, String problem) {
        return new FfmpegStatus(ffmpeg, Optional.empty(), Optional.of(problem));
    }

    /** 변환에 쓸 수 있는지. */
    boolean ready() {
        return version.isPresent();
    }

    /**
     * 화면과 로그에 보일 한 줄.
     * 예: {@code ffmpeg 9.1-essentials_build-www.gyan.dev (PATH)}
     */
    String describe() {
        if (problem.isPresent()) {
            return "ffmpeg를 실행할 수 없음: " + ffmpeg.executable() + " (" + problem.get() + ")";
        }
        String line = version.orElseThrow();
        String shown = line.startsWith(VERSION_PREFIX)
                ? "ffmpeg " + line.substring(VERSION_PREFIX.length()).split(" ", 2)[0]
                : line;
        String where = ffmpeg.equals(Ffmpeg.ON_PATH) ? "PATH" : ffmpeg.executable();
        return shown + " (" + where + ")";
    }
}
