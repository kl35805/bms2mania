package io.github.kl35805.bms2mania.library;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.BmsFile;
import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.RandomSelection;
import io.github.kl35805.bms2mania.chart.Chart;

/**
 * 스캔 목록의 채보 하나.
 * <p>
 * 7키가 아닌 채보도 만든다. 판별 결과까지 캐시해 두면 다시 스캔할 때 바뀌지 않은 파일을 읽지 않아도 된다.
 *
 * @param path             BMS 파일 경로
 * @param hash             원본 파일 해시 (난이도표 레벨 조회용)
 * @param title            제목 (부제 포함, {@link Chart#fullTitle} 규칙)
 * @param artist           아티스트
 * @param playLevel        {@code #PLAYLEVEL} (없으면 빈 문자열, 숫자가 아닌 값도 그대로)
 * @param sevenKey         7키 채보인지 ({@link KeyModeDetector})
 * @param randomSelections {@code #RANDOM}에서 고른 값 (변환과 같이 1번 분기)
 */
public record LibraryEntry(Path path, ChartHash hash, String title, String artist, String playLevel,
        boolean sevenKey, List<RandomSelection> randomSelections) {

    public LibraryEntry {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(hash, "hash");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(artist, "artist");
        Objects.requireNonNull(playLevel, "playLevel");
        randomSelections = List.copyOf(randomSelections);
    }

    /** 파일을 읽어 만든다. 인코딩은 자동 판별한다. */
    public static LibraryEntry read(Path path) throws IOException {
        return of(path, BmsFile.read(path));
    }

    /** 이미 읽은 파일 내용으로 만든다. */
    public static LibraryEntry of(Path path, BmsFile file) {
        BmsChart chart = BmsParser.parse(file.text());
        return new LibraryEntry(path, file.hash(),
                Chart.fullTitle(chart.title(), chart.subtitle()),
                chart.artist().strip(),
                chart.header("PLAYLEVEL").orElse(""),
                KeyModeDetector.isSevenKey(chart),
                chart.randomSelections());
    }
}
