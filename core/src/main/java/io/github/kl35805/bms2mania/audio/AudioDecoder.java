package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** 소리 파일을 {@link Pcm}으로 읽는다. 테스트에서 ffmpeg 없이 가짜 구현으로 바꿀 수 있게 인터페이스로 둔다. */
@FunctionalInterface
public interface AudioDecoder {

    /**
     * @throws IOException 읽지 못했을 때 (파일이 깨졌거나 지원하지 않는 형식)
     */
    Pcm decode(Path file) throws IOException;

    /**
     * 여러 파일을 한꺼번에 읽는다. 결과는 {@code files}와 같은 순서다.
     * 기본 구현은 하나씩 읽는다. 한 번에 읽는 편이 빠른 구현(프로세스를 한 번만 띄우는 ffmpeg 등)은 바꿔 쓴다.
     *
     * @throws IOException 하나라도 읽지 못했을 때. 어느 파일인지는 알려 주지 않을 수 있다.
     */
    default List<Pcm> decodeAll(List<Path> files) throws IOException {
        List<Pcm> sounds = new ArrayList<>(files.size());
        for (Path file : files) {
            sounds.add(decode(file));
        }
        return sounds;
    }
}
