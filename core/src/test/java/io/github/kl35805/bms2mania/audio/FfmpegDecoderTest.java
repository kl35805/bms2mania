package io.github.kl35805.bms2mania.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 실제 ffmpeg로 디코딩한다. {@code gradlew build}에서는 빠지고 {@code gradlew ffmpegTest}로만
 * 실행한다.
 * ffmpeg는 PATH에서 찾고, 시스템 속성 {@code bms2mania.ffmpeg}로 경로를 바꿀 수 있다.
 */
@Tag("ffmpeg")
class FfmpegDecoderTest {

    private static final Ffmpeg FFMPEG = new Ffmpeg(System.getProperty("bms2mania.ffmpeg", "ffmpeg"));

    private final FfmpegDecoder decoder = new FfmpegDecoder(FFMPEG);

    @Test
    void readsVersion() throws IOException {
        assertTrue(FFMPEG.version().startsWith("ffmpeg version"));
    }

    @Test
    void decodesMonoWavToStereo44100(@TempDir Path dir) throws IOException {
        // 22050Hz 모노 0.5초 → 44100Hz 스테레오 약 22050프레임
        Path wav = Wav.constant(dir.resolve("half.wav"), 22_050, 11_025, (short) 1000);

        Pcm pcm = decoder.decode(wav);

        assertTrue(Math.abs(pcm.frames() - 22_050) <= 64, "frames: " + pcm.frames());
        short[] samples = pcm.samples();
        int middle = pcm.frames() / 2 * Pcm.CHANNELS;
        // 모노는 양쪽에 원래 크기 그대로 (ffmpeg의 -ac 2는 0.707배로 줄인다)
        assertEquals(1000, samples[middle]);
        assertEquals(1000, samples[middle + 1]);
    }

    @Test
    void keepsStereoChannels(@TempDir Path dir) throws IOException {
        short[] samples = new short[44_100 * 2];
        for (int i = 0; i < samples.length; i += 2) {
            samples[i] = 1000;
            samples[i + 1] = -500;
        }
        Path wav = Wav.write(dir.resolve("stereo.wav"), 44_100, 2, samples);

        Pcm pcm = decoder.decode(wav);

        assertEquals(44_100, pcm.frames());
        assertEquals(1000, pcm.samples()[100]);
        assertEquals(-500, pcm.samples()[101]);
    }

    @Test
    void decodesOggWithJapaneseName(@TempDir Path dir) throws IOException {
        Path wav = Wav.constant(dir.resolve("source.wav"), 44_100, 44_100, (short) 1000);
        Path ogg = dir.resolve("黒鳶.ogg");
        FFMPEG.run(List.of("-nostdin", "-v", "error", "-i", wav.toString(), "-c:a", "libvorbis", ogg.toString()));

        Pcm pcm = decoder.decode(ogg);

        assertTrue(Math.abs(pcm.frames() - 44_100) <= 2048, "frames: " + pcm.frames());
    }

    @Test
    void brokenFileFails(@TempDir Path dir) throws IOException {
        Path broken = Files.writeString(dir.resolve("broken.wav"), "not audio");

        IOException e = assertThrows(IOException.class, () -> decoder.decode(broken));

        assertTrue(e.getMessage().startsWith("ffmpeg failed"), e.getMessage());
    }

    // ---- 한꺼번에 읽기 ----

    @Test
    void decodeAllMatchesOneByOne(@TempDir Path dir) throws IOException {
        Path mono = Wav.constant(dir.resolve("mono.wav"), 22_050, 4_000, (short) 1000);
        Path stereo = Wav.write(dir.resolve("stereo.wav"), 44_100, 2, new short[] { 1, 2, 3, 4, 5, 6 });
        Path ogg = dir.resolve("黒鳶.ogg");
        FFMPEG.run(List.of("-nostdin", "-v", "error", "-i", mono.toString(), "-c:a", "libvorbis", ogg.toString()));
        List<Path> files = List.of(mono, stereo, ogg);

        List<Pcm> all = decoder.decodeAll(files);

        assertEquals(3, all.size());
        for (int i = 0; i < files.size(); i++) {
            assertArrayEquals(decoder.decode(files.get(i)).samples(), all.get(i).samples(), files.get(i).toString());
        }
    }

    @Test
    void decodeAllFailsWhenAnyFileIsBroken(@TempDir Path dir) throws IOException {
        Path good = Wav.constant(dir.resolve("good.wav"), 44_100, 100, (short) 1);
        Path broken = Files.writeString(dir.resolve("broken.wav"), "not audio");

        assertThrows(IOException.class, () -> decoder.decodeAll(List.of(good, broken)));
    }

    @Test
    void loaderFindsTheBrokenFileInABatch(@TempDir Path dir) throws IOException, InterruptedException {
        Path a = Wav.constant(dir.resolve("a.wav"), 44_100, 100, (short) 1);
        Path b = Wav.constant(dir.resolve("b.wav"), 44_100, 200, (short) 2);
        Path broken = Files.writeString(dir.resolve("broken.wav"), "not audio");

        KeysoundLoader.Result result = new KeysoundLoader(decoder, 1).load(Map.of(1, a, 2, broken, 3, b));

        assertEquals(List.of(1, 3), List.copyOf(result.sounds().keySet()));
        assertEquals(200, result.sounds().get(3).frames());
        assertEquals(List.of(broken), List.copyOf(result.failures().keySet()));
    }
}
