package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * {@link Pcm}을 ffmpeg(libmp3lame)로 mp3 CBR {@value #BITRATE_KBPS}kbps로 만든다.
 * <p>
 * 임시 폴더에 WAV로 쓴 뒤 인코딩하고, 끝나면 임시 폴더를 지운다.
 * mp3 앞에는 인코더 지연(약 25ms)이 붙는다. ffmpeg는 LAME 헤더에 이 길이를 적어
 * 두고, 이 헤더를 읽는 디코더는 지연을 빼고 재생한다.
 */
public final class Mp3Encoder {

    /** 비트레이트 (kbps). */
    public static final int BITRATE_KBPS = 192;

    private final Ffmpeg ffmpeg;

    public Mp3Encoder(Ffmpeg ffmpeg) {
        this.ffmpeg = Objects.requireNonNull(ffmpeg, "ffmpeg");
    }

    /**
     * mp3 파일 내용을 돌려준다.
     *
     * @throws IllegalArgumentException 소리가 없을 때 (길이 0)
     * @throws IOException              ffmpeg가 실패했을 때
     */
    public byte[] encode(Pcm pcm) throws IOException {
        if (pcm.frames() == 0) {
            throw new IllegalArgumentException("nothing to encode");
        }
        try (TempFolder temp = TempFolder.create()) {
            Path wav = temp.path().resolve("audio.wav");
            Path mp3 = temp.path().resolve("audio.mp3");
            WavWriter.write(wav, pcm);
            ffmpeg.run(List.of("-nostdin", "-v", "error", "-y", "-i", wav.toString(), "-map_metadata", "-1",
                    "-codec:a", "libmp3lame", "-b:a", BITRATE_KBPS + "k", mp3.toString()));
            return Files.readAllBytes(mp3);
        }
    }
}
