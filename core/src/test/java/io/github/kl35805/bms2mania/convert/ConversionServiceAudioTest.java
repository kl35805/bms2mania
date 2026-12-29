package io.github.kl35805.bms2mania.convert;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.kl35805.bms2mania.audio.Ffmpeg;
import io.github.kl35805.bms2mania.audio.FfmpegDecoder;
import io.github.kl35805.bms2mania.audio.Pcm;
import io.github.kl35805.bms2mania.audio.SongAudio;
import io.github.kl35805.bms2mania.audio.WavWriter;
import io.github.kl35805.bms2mania.table.TableIndex;

/** 실제 ffmpeg로 음원까지 변환한다. {@code gradlew ffmpegTest}로만 실행한다. */
@Tag("ffmpeg")
class ConversionServiceAudioTest {

    private static final Ffmpeg FFMPEG = new Ffmpeg(System.getProperty("bms2mania.ffmpeg", "ffmpeg"));

    /** zip 안의 파일 이름과 내용. */
    private static Map<String, byte[]> read(Path osz) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (InputStream in = Files.newInputStream(osz);
                ZipInputStream zip = new ZipInputStream(in, StandardCharsets.UTF_8)) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), zip.readAllBytes());
            }
        }
        return files;
    }

    @Test
    void putsMixedMp3AndSilentHitsoundsInOsz(@TempDir Path dir) throws IOException {
        short[] kick = new short[4410 * Pcm.CHANNELS]; // 0.1초
        Arrays.fill(kick, (short) 8000);
        WavWriter.write(dir.resolve("kick.wav"), new Pcm(kick));
        // BPM 120: 마디 1(2000ms)에 kick, 같은 자리에 못 찾는 lost.wav
        Path bms = Files.writeString(dir.resolve("chart.bms"), String.join("\r\n",
                "#TITLE Moon", "#ARTIST Artist", "#BPM 120", "#WAV01 kick.wav", "#WAV02 lost.wav",
                "#00111:01", "#00112:02"));

        ConversionService.Result result = ConversionService.convertWithAudio(bms, dir.resolve("out"),
                TableIndex.of(Map.of()), Optional.empty(), FFMPEG);

        Map<String, byte[]> files = read(result.osz());
        assertEquals(List.of("Artist - Moon (bms2mania) [Unlisted].osu", "audio.mp3", "normal-hitnormal.wav",
                "normal-hitwhistle.wav", "normal-hitfinish.wav", "normal-hitclap.wav"), List.copyOf(files.keySet()));
        String osu = new String(files.get("Artist - Moon (bms2mania) [Unlisted].osu"), StandardCharsets.UTF_8);
        assertTrue(osu.contains("AudioFilename: audio.mp3\r\n"));

        SongAudio.Report audio = result.audio().orElseThrow();
        assertEquals(2, audio.events());
        assertEquals(1, audio.files());
        assertEquals(Map.of(2, "lost.wav"), audio.missing());
        assertEquals(1, audio.skipped());
        assertEquals(8000, audio.peak());
        assertEquals(0.0, audio.gainDb());
        assertEquals(3.0, audio.seconds(), 1e-9); // 마지막 노트 2000ms + 1초

        Path mp3 = Files.write(dir.resolve("audio.mp3"), files.get("audio.mp3"));
        Pcm decoded = new FfmpegDecoder(FFMPEG).decode(mp3);
        assertEquals(3 * Pcm.SAMPLE_RATE, decoded.frames());
        // 2000ms 앞은 무음, 그 뒤에 kick
        short[] samples = decoded.samples();
        int at = 2 * Pcm.SAMPLE_RATE * Pcm.CHANNELS;
        assertArrayEquals(new short[100], Arrays.copyOfRange(samples, at - 2000, at - 1900));
        assertTrue(Math.abs(samples[at + 2000] - 8000) < 800, "sample: " + samples[at + 2000]);
    }
}
