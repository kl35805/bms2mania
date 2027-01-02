package io.github.kl35805.bms2mania.convert;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.kl35805.bms2mania.audio.Ffmpeg;
import io.github.kl35805.bms2mania.audio.SongAudio;
import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.BmsFile;
import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.bms.ParseWarning;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.chart.Chart;
import io.github.kl35805.bms2mania.chart.ChartWarning;
import io.github.kl35805.bms2mania.osu.BackgroundImage;
import io.github.kl35805.bms2mania.osu.Hitsounds;
import io.github.kl35805.bms2mania.osu.OsuWriter;
import io.github.kl35805.bms2mania.osu.OszNames;
import io.github.kl35805.bms2mania.osu.OszWriter;
import io.github.kl35805.bms2mania.table.LevelFormatter;
import io.github.kl35805.bms2mania.table.TableIndex;
import io.github.kl35805.bms2mania.table.TableLevel;

/**
 * BMS 파일 하나를 {@code .osz}로 변환한다.
 * <p>
 * 파일 읽기 → 파싱 → 채보 해석 → 레벨 조회 → {@code .osu} 작성 → {@code .osz} 묶기 순서로
 * 각 단계를 잇기만 하고, 실제 처리는 각 단계의 클래스가 맡는다.
 * <p>
 * 음원을 넣으면 키음을 모두 합친 {@code audio.mp3}와 기본 타격음을 끄는 무음 샘플도 넣는다
 * ({@link SongAudio}, {@link Hitsounds}). 음원은 반드시 변환하는 BMS 파일로 만든다.
 * 같은 곡의 다른 난이도와 음원을 공유하면 난이도마다 BPM 변화가 달라 싱크가 어긋날 수 있다.
 * <p>
 * "채보만 변환"은 음원 없이 {@code .osu}와 배경 이미지만 넣는다.
 * 음원이 없어도 osu! stable에서 플레이할 수 있다.
 * <p>
 * 배경 이미지는 두 방식 모두 넣는다({@link BackgroundImage}). 찾지 못하면 배경 없이 변환한다.
 */
public final class ConversionService {

    private ConversionService() {
    }

    /**
     * 변환 결과.
     *
     * @param osz              만든 {@code .osz} 파일 경로
     * @param levels           난이도표 레벨 (표 순서, 어느 표에도 없으면 빈 목록)
     * @param parseWarnings    파싱 경고 (줄 번호 순서)
     * @param chartWarnings    채보 해석과 {@code .osu} 작성 경고 (위치 순서)
     * @param randomSelections {@code #RANDOM}에서 고른 값 (파일에 나온 순서)
     * @param droppedScratch   버린 스크래치 노트 수
     * @param spacing          같은 레인에서 너무 가까운 노트를 정리한 결과
     * @param encoding         읽은 인코딩
     * @param encodingDetected 인코딩을 자동 판별했으면 {@code true}, 직접 지정했으면 {@code false}
     * @param background       배경 이미지를 찾은 과정
     * @param audio            음원을 만든 과정 (채보만 변환했으면 빈 값)
     */
    public record Result(Path osz, List<TableLevel> levels, List<ParseWarning> parseWarnings,
            List<ChartWarning> chartWarnings, List<RandomSelection> randomSelections, int droppedScratch,
            OsuWriter.Spacing spacing, TextEncoding encoding, boolean encodingDetected,
            BackgroundImage.Report background, Optional<SongAudio.Report> audio) {

        public Result {
            Objects.requireNonNull(osz);
            Objects.requireNonNull(spacing);
            Objects.requireNonNull(encoding);
            Objects.requireNonNull(background);
            Objects.requireNonNull(audio);
            levels = List.copyOf(levels);
            parseWarnings = List.copyOf(parseWarnings);
            chartWarnings = List.copyOf(chartWarnings);
            randomSelections = List.copyOf(randomSelections);
        }

        /** {@code .osu}에 쓴 Version (예: {@code st12 · dy7}, {@code Unlisted}). */
        public String version() {
            return LevelFormatter.version(levels);
        }
    }

    /**
     * 음원 없이 채보만 변환한다.
     * <p>
     * 출력 폴더가 없으면 만들고, 같은 이름의 {@code .osz}가 있으면 덮어쓴다.
     * Version·Tags·파일 이름에는 원본 파일 해시로 찾은 난이도표 레벨을 쓴다.
     *
     * @param bms       BMS 파일
     * @param outputDir {@code .osz}를 저장할 폴더
     * @param tables    난이도표 레벨 색인
     */
    public static Result convertChartOnly(Path bms, Path outputDir, TableIndex tables) throws IOException {
        return convertChartOnly(bms, outputDir, tables, Optional.empty());
    }

    /**
     * 인코딩을 직접 지정해 채보만 변환한다. 자동 판별이 틀려 제목이 깨질 때 쓴다.
     * 해시는 원본 바이트로 구하므로 인코딩과 상관없이 같다.
     * 제목·아티스트와 파일 이름은 지정한 인코딩으로 읽은 값을 쓴다.
     *
     * @param bms       BMS 파일
     * @param outputDir {@code .osz}를 저장할 폴더
     * @param tables    난이도표 레벨 색인
     * @param encoding  읽을 인코딩 (빈 값이면 자동 판별)
     */
    public static Result convertChartOnly(Path bms, Path outputDir, TableIndex tables,
            Optional<TextEncoding> encoding) throws IOException {
        return convert(bms, outputDir, tables, encoding, Optional.empty());
    }

    /**
     * 음원까지 만들어 변환한다. 키음을 못 찾거나 디코딩하지 못해도 변환은 계속하고,
     * 결과의 {@link Result#audio()}에 남긴다.
     *
     * @param bms       BMS 파일
     * @param outputDir {@code .osz}를 저장할 폴더
     * @param tables    난이도표 레벨 색인
     * @param encoding  읽을 인코딩 (빈 값이면 자동 판별)
     * @param ffmpeg    디코딩과 인코딩에 쓸 ffmpeg
     * @throws IOException ffmpeg를 실행할 수 없을 때, 폴더나 파일을 읽고 쓰지 못했을 때,
     *                     중단됐을 때({@link InterruptedIOException})
     */
    public static Result convertWithAudio(Path bms, Path outputDir, TableIndex tables,
            Optional<TextEncoding> encoding, Ffmpeg ffmpeg) throws IOException {
        return convert(bms, outputDir, tables, encoding, Optional.of(ffmpeg));
    }

    private static Result convert(Path bms, Path outputDir, TableIndex tables, Optional<TextEncoding> encoding,
            Optional<Ffmpeg> ffmpeg) throws IOException {
        BmsFile detected = BmsFile.read(bms);
        BmsFile file = encoding.map(detected::withEncoding).orElse(detected);
        BmsChart parsed = BmsParser.parse(file.text());
        Chart chart = Chart.from(parsed);
        List<TableLevel> levels = tables.levels(file.hash());
        String version = LevelFormatter.version(levels);
        BackgroundImage.Result background = BackgroundImage.load(bms, parsed);
        OsuWriter.Result osu = OsuWriter.write(chart, version, LevelFormatter.tags(levels),
                background.entry().map(OszWriter.Entry::name));

        String osuName = OszNames.osuFileName(chart.artist(), chart.title(), version);
        Path osz = outputDir.resolve(OszNames.oszFileName(chart.artist(), chart.title(), version, file.hash()));

        List<OszWriter.Entry> entries = new ArrayList<>();
        entries.add(OszWriter.Entry.text(osuName, osu.text()));
        background.entry().ifPresent(entries::add);
        Optional<SongAudio.Report> audio = Optional.empty();
        if (ffmpeg.isPresent()) {
            SongAudio.Result song = render(bms, parsed, chart, ffmpeg.get());
            entries.add(new OszWriter.Entry(OsuWriter.AUDIO_FILENAME, song.mp3()));
            entries.addAll(Hitsounds.silent());
            audio = Optional.of(song.report());
        }

        Files.createDirectories(outputDir);
        OszWriter.write(osz, entries);

        List<ChartWarning> chartWarnings = new ArrayList<>(chart.warnings());
        chartWarnings.addAll(osu.warnings());
        chartWarnings.sort(Comparator.comparing(ChartWarning::position));

        return new Result(osz, levels, parsed.warnings(), chartWarnings, parsed.randomSelections(),
                chart.droppedScratch(), osu.spacing(), file.encoding(), file.encodingDetected(), background.report(),
                audio);
    }

    private static SongAudio.Result render(Path bms, BmsChart parsed, Chart chart, Ffmpeg ffmpeg)
            throws IOException {
        try {
            return SongAudio.render(bms, parsed.wavs(), chart, ffmpeg);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("interrupted while making audio");
        }
    }
}
