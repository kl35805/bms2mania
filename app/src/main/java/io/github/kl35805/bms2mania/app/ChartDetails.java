package io.github.kl35805.bms2mania.app;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.kl35805.bms2mania.bms.BmsChart;
import io.github.kl35805.bms2mania.bms.BmsFile;
import io.github.kl35805.bms2mania.bms.BmsParser;
import io.github.kl35805.bms2mania.bms.ChartHash;
import io.github.kl35805.bms2mania.bms.TextEncoding;
import io.github.kl35805.bms2mania.chart.Chart;
import io.github.kl35805.bms2mania.chart.Note;
import io.github.kl35805.bms2mania.chart.Timing;
import io.github.kl35805.bms2mania.table.LevelFormatter;
import io.github.kl35805.bms2mania.table.TableIndex;

/**
 * 목록에서 고른 채보의 정보 칸에 보일 항목.
 * <p>
 * 스캔 결과가 아니라 파일을 다시 읽어, 변환할 때와 같은 방법으로 만든다. 그래서 Version은 변환 결과와 같다.
 * 인코딩을 지정하면 그 인코딩으로 읽어, 바꾼 제목을 변환 전에 확인할 수 있다.
 * JavaFX와 떼어 두어 화면 없이 테스트한다.
 *
 * @param fields 보일 항목 (보일 순서)
 */
record ChartDetails(List<Field> fields) {

    /**
     * 정보 한 줄.
     *
     * @param label 이름
     * @param value 값
     */
    record Field(String label, String value) {

        Field {
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(value, "value");
        }
    }

    ChartDetails {
        fields = List.copyOf(fields);
    }

    /**
     * 파일을 읽어 정보를 만든다.
     *
     * @param path        BMS 파일
     * @param scannedHash 스캔했을 때의 해시 (다르면 스캔 뒤에 바뀐 것)
     * @param index       표 레벨 색인
     * @param encoding    읽을 인코딩 (빈 값이면 자동 판별)
     */
    static ChartDetails read(Path path, ChartHash scannedHash, TableIndex index, Optional<TextEncoding> encoding)
            throws IOException {
        BmsFile detected = BmsFile.read(path);
        BmsFile file = encoding.map(detected::withEncoding).orElse(detected);
        BmsChart parsed = BmsParser.parse(file.text());
        Chart chart = Chart.from(parsed);

        List<Field> fields = new ArrayList<>();
        fields.add(new Field("제목", chart.title()));
        fields.add(new Field("아티스트", chart.artist()));
        fields.add(new Field("레벨", parsed.header("PLAYLEVEL").orElse("")));
        fields.add(new Field("Version", LevelFormatter.version(index.levels(file.hash()))));
        fields.add(new Field("BPM", bpm(chart.timing())));
        fields.add(new Field("노트", notes(chart)));
        fields.add(new Field("인코딩", file.encoding().displayName()
                + (file.encodingDetected() ? " (자동 판별)" : " (직접 지정)")
                + (file.hasMalformedText() ? " · 깨진 글자 있음, 인코딩이 틀렸을 수 있음" : "")));
        if (!parsed.randomSelections().isEmpty()) {
            fields.add(new Field("#RANDOM", parsed.randomSelections().size() + "개 (1번 분기로 변환)"));
        }
        fields.add(new Field("파일", path.toString()));
        if (!file.hash().equals(scannedHash)) {
            fields.add(new Field("주의", "스캔한 뒤 파일이 바뀌었습니다. 다시 스캔하면 목록에도 반영됩니다."));
        }
        return new ChartDetails(fields);
    }

    /** 예: {@code 150}, {@code 75 ~ 300 (시작 150) · 정지 2개}. */
    private static String bpm(Timing timing) {
        DoubleSummaryStatistics bpms = timing.bpmChanges().stream().mapToDouble(Timing.BpmChange::bpm)
                .summaryStatistics();
        double start = timing.bpmChanges().getFirst().bpm();
        String text = bpms.getMin() == bpms.getMax() ? number(start)
                : number(bpms.getMin()) + " ~ " + number(bpms.getMax()) + " (시작 " + number(start) + ")";
        return timing.stops().isEmpty() ? text : text + " · 정지 " + timing.stops().size() + "개";
    }

    /** 예: {@code 1234개 (롱노트 56개) · 버릴 스크래치 78개}. */
    private static String notes(Chart chart) {
        long holds = chart.notes().stream().filter(Note.Hold.class::isInstance).count();
        String text = chart.notes().size() + "개";
        if (holds > 0) {
            text += " (롱노트 " + holds + "개)";
        }
        if (chart.droppedScratch() > 0) {
            text += " · 버릴 스크래치 " + chart.droppedScratch() + "개";
        }
        return text;
    }

    /** 소수점 둘째 자리까지, 끝의 0은 뺀다. */
    private static String number(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
