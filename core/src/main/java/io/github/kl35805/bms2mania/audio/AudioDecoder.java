package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.file.Path;

/** 소리 파일을 {@link Pcm}으로 읽는다. 테스트에서 ffmpeg 없이 가짜 구현으로 바꿀 수 있게 인터페이스로 둔다. */
@FunctionalInterface
public interface AudioDecoder {

    /**
     * @throws IOException 읽지 못했을 때 (파일이 깨졌거나 지원하지 않는 형식)
     */
    Pcm decode(Path file) throws IOException;
}
