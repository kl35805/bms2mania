package io.github.kl35805.bms2mania.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 사용자 설정.
 * <p>
 * BMS 폴더는 LR2 등 구동기처럼 여러 개를 등록한다. 절대 경로로 바꿔 보관하고, 같은 폴더는 한 번만 둔다.
 * 한 폴더가 다른 폴더 안에 있어도 그대로 둔다. 스캔할 때 같은 파일은 한 번만 읽는다.
 * 없는 폴더도 지우지 않는다. 외장 드라이브를 잠깐 뺀 경우처럼 다시 생길 수 있기 때문이다.
 * <p>
 * 바꾸는 메서드는 새 설정을 돌려준다.
 *
 * @param bmsFolders   BMS 폴더 (절대 경로, 등록 순서)
 * @param outputFolder {@code .osz}를 저장할 폴더 (아직 고르지 않았으면 빈 값)
 * @param ffmpeg       ffmpeg 실행 파일 (지정하지 않았으면 빈 값)
 */
public record AppSettings(List<Path> bmsFolders, Optional<Path> outputFolder, Optional<Path> ffmpeg) {

    public AppSettings {
        Set<Path> folders = new LinkedHashSet<>();
        for (Path folder : bmsFolders) {
            folders.add(absolute(folder));
        }
        bmsFolders = List.copyOf(folders);
        outputFolder = Objects.requireNonNull(outputFolder, "outputFolder").map(AppSettings::absolute);
        ffmpeg = Objects.requireNonNull(ffmpeg, "ffmpeg").map(AppSettings::absolute);
    }

    /** 처음 실행했을 때의 설정: 등록 폴더 없음, 출력 폴더·ffmpeg 미지정. */
    public static AppSettings defaults() {
        return new AppSettings(List.of(), Optional.empty(), Optional.empty());
    }

    /** BMS 폴더를 끝에 추가한다. 이미 있으면 그대로. */
    public AppSettings withBmsFolder(Path folder) {
        List<Path> folders = new ArrayList<>(bmsFolders);
        folders.add(folder);
        return new AppSettings(folders, outputFolder, ffmpeg);
    }

    /** BMS 폴더를 뺀다. 없으면 그대로. */
    public AppSettings withoutBmsFolder(Path folder) {
        Path target = absolute(folder);
        List<Path> folders = bmsFolders.stream().filter(path -> !path.equals(target)).toList();
        return new AppSettings(folders, outputFolder, ffmpeg);
    }

    /** 출력 폴더를 정한다. */
    public AppSettings withOutputFolder(Path folder) {
        return new AppSettings(bmsFolders, Optional.of(folder), ffmpeg);
    }

    /** ffmpeg 실행 파일을 정한다. */
    public AppSettings withFfmpeg(Path file) {
        return new AppSettings(bmsFolders, outputFolder, Optional.of(file));
    }

    /** ffmpeg 실행 파일 지정을 지운다. 그러면 PATH의 ffmpeg를 쓴다. */
    public AppSettings withoutFfmpeg() {
        return new AppSettings(bmsFolders, outputFolder, Optional.empty());
    }

    private static Path absolute(Path path) {
        return path.toAbsolutePath().normalize();
    }
}
