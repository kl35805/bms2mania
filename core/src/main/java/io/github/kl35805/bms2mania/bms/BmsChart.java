package io.github.kl35805.bms2mania.bms;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * BMS 파일 하나를 파싱한 결과.
 * <p>
 * 파일에 적힌 내용을 해석 없이 정리만 해 둔 모델이다. 롱노트 짝 맞추기, 시간 계산 같은 해석은
 * 다음 단계에서 한다. {@code #RANDOM}은 이미 분기를 고른 뒤의 내용이다.
 * 모든 컬렉션은 생성 시 복사되어 수정할 수 없다.
 *
 * @param headers          헤더 (키는 대문자, 같은 헤더가 여러 번 나오면 마지막 값)
 * @param wavs             {@code #WAVxx} 정의 (ID → 파일 이름)
 * @param bpms             {@code #BPMxx} 정의 (ID → BPM)
 * @param stops            {@code #STOPxx} 정의 (ID → 1/192 마디 단위 길이)
 * @param measureLengths   ch02 마디 길이 (마디 번호 → 배율), 없는 마디는 1.0
 * @param events           채널 이벤트 (파일에 나온 순서)
 * @param warnings         파싱 경고 (줄 번호 순서)
 * @param randomSelections {@code #RANDOM}에서 고른 값 (파일에 나온 순서)
 * @param idBase           정의 번호와 채널 값의 진법 ({@code #BASE})
 */
public record BmsChart(
        Map<String, String> headers,
        Map<Integer, String> wavs,
        Map<Integer, Double> bpms,
        Map<Integer, Double> stops,
        Map<Integer, Double> measureLengths,
        List<ChannelEvent> events,
        List<ParseWarning> warnings,
        List<RandomSelection> randomSelections,
        IdBase idBase) {

    /** {@code #BPM}이 없을 때 쓰는 시작 BPM. 원본 규격의 기본값이다. */
    public static final double DEFAULT_BPM = 130.0;

    /** ch02가 없는 마디의 길이 (4/4). */
    public static final double DEFAULT_MEASURE_LENGTH = 1.0;

    /** {@code #LNTYPE}이 없을 때의 롱노트 방식. */
    public static final int DEFAULT_LN_TYPE = 1;

    public BmsChart {
        for (String key : headers.keySet()) {
            if (!key.equals(key.toUpperCase(Locale.ROOT))) {
                throw new IllegalArgumentException("header key must be uppercase: " + key);
            }
        }
        headers = Map.copyOf(headers);
        wavs = Map.copyOf(wavs);
        bpms = Map.copyOf(bpms);
        stops = Map.copyOf(stops);
        measureLengths = Map.copyOf(measureLengths);
        events = List.copyOf(events);
        warnings = List.copyOf(warnings);
        randomSelections = List.copyOf(randomSelections);
        Objects.requireNonNull(idBase, "idBase");
    }

    /** 헤더 값. 이름은 대소문자를 구분하지 않는다. */
    public Optional<String> header(String name) {
        return Optional.ofNullable(headers.get(name.toUpperCase(Locale.ROOT)));
    }

    public String title() {
        return header("TITLE").orElse("");
    }

    public String subtitle() {
        return header("SUBTITLE").orElse("");
    }

    public String artist() {
        return header("ARTIST").orElse("");
    }

    /** 시작 BPM. 없거나 양의 숫자가 아니면 {@link #DEFAULT_BPM}. */
    public double initialBpm() {
        return header("BPM")
                .flatMap(BmsChart::parsePositive)
                .orElse(DEFAULT_BPM);
    }

    /** 롱노트 방식. 없거나 정수가 아니면 {@link #DEFAULT_LN_TYPE}. */
    public int lnType() {
        try {
            return header("LNTYPE").map(v -> Integer.parseInt(v.trim())).orElse(DEFAULT_LN_TYPE);
        } catch (NumberFormatException e) {
            return DEFAULT_LN_TYPE;
        }
    }

    /** {@code #LNOBJ}로 지정한 롱노트 끝 표시 값. 없거나 {@link #idBase()} 2자리가 아니면 비어 있다. */
    public OptionalInt lnObj() {
        Optional<String> value = header("LNOBJ");
        if (value.isEmpty()) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(idBase.parse(value.get().trim()));
        } catch (IllegalArgumentException e) {
            return OptionalInt.empty();
        }
    }

    /** 마디 길이 배율. ch02가 없으면 {@link #DEFAULT_MEASURE_LENGTH}. */
    public double measureLength(int measure) {
        return measureLengths.getOrDefault(measure, DEFAULT_MEASURE_LENGTH);
    }

    private static Optional<Double> parsePositive(String text) {
        try {
            double value = Double.parseDouble(text.trim());
            return Double.isFinite(value) && value > 0 ? Optional.of(value) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
