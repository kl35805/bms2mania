package io.github.kl35805.bms2mania.audio;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.IdBase;
import io.github.kl35805.bms2mania.chart.Chart;
import io.github.kl35805.bms2mania.chart.Note;
import io.github.kl35805.bms2mania.chart.Position;

/**
 * 채보 하나의 키음을 모두 합쳐 mp3 음원을 만든다.
 * <p>
 * 소리 이벤트 → 키음 파일 찾기 → 디코딩 → 믹싱 → mp3 순서로 각 단계를 잇는다.
 * 음원은 적어도 마지막 노트가 끝나고 {@value #TAIL_SECONDS}초 뒤까지 이어진다.
 * 키음을 못 찾아도 노트보다 먼저 음원이 끝나지 않게 하려는 것이다.
 */
public final class SongAudio {

    /** 마지막 노트 뒤에 남기는 길이 (초). */
    static final int TAIL_SECONDS = 1;

    /**
     * 음원을 만든 과정.
     *
     * @param events    소리 이벤트 수
     * @param files     디코딩한 키음 파일 수 (실패 포함)
     * @param missing   파일을 찾지 못한 ID → {@code #WAV}에 적힌 이름
     * @param undefined {@code #WAV} 정의가 없는 ID 수
     * @param failures  디코딩하지 못한 파일 → 이유
     * @param skipped   소리가 없어 건너뛴 이벤트 수
     * @param seconds   음원 길이 (초)
     * @param peak      줄이기 전 피크 (16비트 기준)
     * @param gainDb    곡 전체를 줄인 정도 (dB, 줄이지 않았으면 0)
     * @param mp3Bytes  mp3 크기 (바이트)
     * @param idBase    ID를 글자로 적을 때의 진법 ({@code #BASE})
     */
    public record Report(int events, int files, SortedMap<Integer, String> missing, int undefined,
            Map<Path, String> failures, int skipped, double seconds, int peak, double gainDb, long mp3Bytes,
            IdBase idBase) {

        public Report {
            missing = new TreeMap<>(missing);
            failures = Map.copyOf(failures);
            Objects.requireNonNull(idBase, "idBase");
        }
    }

    /**
     * 만든 음원.
     *
     * @param mp3    mp3 파일 내용
     * @param report 만든 과정
     */
    public record Result(byte[] mp3, Report report) {

        public Result {
            Objects.requireNonNull(mp3, "mp3");
            Objects.requireNonNull(report, "report");
        }
    }

    private SongAudio() {
    }

    /**
     * 음원을 만든다.
     *
     * @param bmsFile BMS 파일 (키음 파일은 이 파일의 폴더를 기준으로 찾는다)
     * @param parsed  파싱한 BMS ({@code #WAV} 정의와 진법)
     * @param chart   채보
     * @param ffmpeg  디코딩과 인코딩에 쓸 ffmpeg
     * @throws IOException          ffmpeg를 실행할 수 없거나, 폴더를 읽지 못했거나, 인코딩이 실패했을 때
     * @throws InterruptedException 디코딩을 기다리는 중에 중단됐을 때
     */
    public static Result render(Path bmsFile, BmsChart parsed, Chart chart, Ffmpeg ffmpeg)
            throws IOException, InterruptedException {
        try {
            ffmpeg.version();
        } catch (IOException e) {
            throw new IOException("cannot run ffmpeg: " + ffmpeg.executable() + " (" + e.getMessage() + ")", e);
        }
        List<SoundEvent> events = SoundEvent.of(chart);
        SortedSet<Integer> ids = new TreeSet<>(events.stream().map(SoundEvent::wav).toList());
        KeysoundFinder.Result found = new KeysoundFinder(bmsFile).find(ids, parsed.wavs());
        KeysoundLoader.Result loaded = new KeysoundLoader(new FfmpegDecoder(ffmpeg)).load(found.found());

        Mixer.Result mixed;
        try {
            mixed = Mixer.mix(events, loaded.sounds());
        } catch (IllegalArgumentException e) {
            throw new IOException("cannot make audio: " + e.getMessage(), e);
        }
        Pcm pcm = mixed.pcm().atLeast(endFrame(chart));
        byte[] mp3 = new Mp3Encoder(ffmpeg).encode(pcm);

        int files = (int) found.found().values().stream().distinct().count();
        Report report = new Report(events.size(), files, found.missing(), found.undefined(), loaded.failures(),
                mixed.skipped(), pcm.seconds(), mixed.peak(), mixed.gainDb(), mp3.length, parsed.idBase());
        return new Result(mp3, report);
    }

    /** 마지막 노트(롱노트는 끝)에서 {@link #TAIL_SECONDS}초 뒤의 프레임. 노트가 없으면 그 길이만. */
    static int endFrame(Chart chart) {
        long last = 0;
        for (Note note : chart.notes()) {
            Position end = note instanceof Note.Hold hold ? hold.end() : note.position();
            last = Math.max(last, SoundEvent.frameAt(chart.timing(), end));
        }
        return Math.toIntExact(Math.min(last + (long) TAIL_SECONDS * Pcm.SAMPLE_RATE, Mixer.MAX_FRAMES));
    }
}
