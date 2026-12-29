package io.github.kl35805.bms2mania.bms;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BMS 텍스트를 읽어 {@link BmsChart}로 정리한다.
 * <p>
 * 줄 단위로 읽으며, {@code #}으로 시작하지 않는 줄은 주석으로 보고 건너뛴다.
 * 형식이 깨진 줄은 예외를 던지지 않고 {@link ParseWarning}으로 남긴 뒤 다음 줄로 넘어간다.
 * <p>
 * 파싱 전에 {@link RandomResolver}로 {@code #RANDOM} 분기를 골라, 선택된 줄만 읽는다.
 */
public final class BmsParser {

    /** 메인 데이터 줄: {@code #마디(10진 3자리) 채널(2자리):데이터}. */
    private static final Pattern CHANNEL_LINE = Pattern.compile("#(\\d{3})([0-9A-Za-z]{2}):(.*)");

    /** 헤더와 데이터를 나누는 공백. 탭도 허용한다. */
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final Map<String, String> headers = new HashMap<>();
    private final Map<Integer, String> wavs = new HashMap<>();
    private final Map<Integer, Double> bpms = new HashMap<>();
    private final Map<Integer, Double> stops = new HashMap<>();
    private final Map<Integer, Double> measureLengths = new HashMap<>();
    private final List<ChannelEvent> events = new ArrayList<>();
    private final List<ParseWarning> warnings = new ArrayList<>();

    private BmsParser() {
    }

    /** BMS 텍스트 전체를 파싱한다. {@code #RANDOM}은 항상 1번 분기를 고른다. */
    public static BmsChart parse(String text) {
        return parse(text, RandomStrategy.FIRST);
    }

    /** BMS 텍스트 전체를 파싱한다. {@code #RANDOM}은 주어진 규칙으로 고른다. */
    public static BmsChart parse(String text, RandomStrategy strategy) {
        RandomResolver.Result resolved = RandomResolver.resolve(text.lines().toList(), strategy);
        BmsParser parser = new BmsParser();
        for (RandomResolver.Line line : resolved.lines()) {
            parser.parseLine(line.number(), line.text());
        }
        List<ParseWarning> warnings = new ArrayList<>(resolved.warnings());
        warnings.addAll(parser.warnings);
        warnings.sort(Comparator.comparingInt(ParseWarning::lineNumber));
        return new BmsChart(parser.headers, parser.wavs, parser.bpms, parser.stops,
                parser.measureLengths, parser.events, warnings, resolved.selections());
    }

    private void parseLine(int lineNumber, String rawLine) {
        String line = rawLine.strip();
        if (!line.startsWith("#")) {
            return; // 주석
        }
        Matcher channel = CHANNEL_LINE.matcher(line);
        if (channel.matches()) {
            int measure = Integer.parseInt(channel.group(1));
            String channelId = channel.group(2).toUpperCase(Locale.ROOT);
            String data = channel.group(3).strip();
            if (channelId.equals("02")) {
                parseMeasureLength(lineNumber, line, measure, data);
            } else {
                parseObjects(lineNumber, line, measure, channelId, data);
            }
        } else {
            parseCommand(lineNumber, line);
        }
    }

    /** ch02: 데이터 전체가 10진수 하나. 같은 마디가 여러 번 나오면 마지막 값. */
    private void parseMeasureLength(int lineNumber, String line, int measure, String data) {
        parsePositive(data).ifPresentOrElse(
                length -> measureLengths.put(measure, length),
                () -> warn(lineNumber, line, "마디 길이가 양의 숫자가 아님"));
    }

    /** 나머지 채널: 2글자씩 끊어 칸을 나눈다. ch03은 16진수, 그 밖은 36진수. */
    private void parseObjects(int lineNumber, String line, int measure, String channelId, String data) {
        if (data.isEmpty()) {
            warn(lineNumber, line, "데이터가 비어 있음");
            return;
        }
        if (data.length() % 2 != 0) {
            warn(lineNumber, line, "데이터 길이가 홀수");
            return;
        }
        int size = data.length() / 2;
        for (int index = 0; index < size; index++) {
            String pair = data.substring(index * 2, index * 2 + 2);
            if (pair.equals("00")) {
                continue; // 빈 칸
            }
            try {
                int value = channelId.equals("03") ? parseHex(pair) : Base36.parse(pair);
                events.add(new ChannelEvent(measure, channelId, index, size, value));
            } catch (IllegalArgumentException e) {
                warn(lineNumber, line, "잘못된 값 " + pair);
            }
        }
    }

    /** 헤더, 정의, 제어문 줄: {@code #이름 값}. */
    private void parseCommand(int lineNumber, String line) {
        String[] parts = WHITESPACE.split(line.substring(1), 2);
        String name = parts[0].toUpperCase(Locale.ROOT);
        String value = parts.length > 1 ? parts[1].strip() : "";

        if (name.isEmpty() || !Character.isLetter(name.charAt(0))) {
            warn(lineNumber, line, "알 수 없는 형식");
        } else if (isDefinition(name, "WAV")) {
            parseWav(lineNumber, line, name, value);
        } else if (isDefinition(name, "BPM")) {
            parseNumberDefinition(lineNumber, line, name, value, bpms, "BPM 정의가 양의 숫자가 아님");
        } else if (isDefinition(name, "STOP")) {
            parseNumberDefinition(lineNumber, line, name, value, stops, "STOP 정의가 양의 숫자가 아님");
        } else {
            headers.put(name, value); // 같은 헤더가 다시 나오면 마지막 값
        }
    }

    /** {@code WAV01}처럼 접두어 뒤에 정확히 2글자가 붙은 이름인지. {@code BPM} 단독은 헤더다. */
    private static boolean isDefinition(String name, String prefix) {
        return name.length() == prefix.length() + 2 && name.startsWith(prefix);
    }

    private void parseWav(int lineNumber, String line, String name, String value) {
        Optional<Integer> id = parseId(name);
        if (id.isEmpty()) {
            warn(lineNumber, line, "정의 번호가 36진수 2자리가 아님");
        } else if (value.isEmpty()) {
            warn(lineNumber, line, "WAV 파일 이름이 비어 있음");
        } else {
            wavs.put(id.get(), value);
        }
    }

    private void parseNumberDefinition(int lineNumber, String line, String name, String value,
            Map<Integer, Double> target, String invalidValueReason) {
        Optional<Integer> id = parseId(name);
        Optional<Double> number = parsePositive(value);
        if (id.isEmpty()) {
            warn(lineNumber, line, "정의 번호가 36진수 2자리가 아님");
        } else if (number.isEmpty()) {
            warn(lineNumber, line, invalidValueReason);
        } else {
            target.put(id.get(), number.get());
        }
    }

    /** 이름의 마지막 2글자를 36진수 정의 번호로 읽는다. */
    private static Optional<Integer> parseId(String name) {
        try {
            return Optional.of(Base36.parse(name.substring(name.length() - 2)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static int parseHex(String pair) {
        int high = Character.digit(pair.charAt(0), 16);
        int low = Character.digit(pair.charAt(1), 16);
        if (high < 0 || low < 0) {
            throw new IllegalArgumentException("Invalid hex value: " + pair);
        }
        return high * 16 + low;
    }

    private static Optional<Double> parsePositive(String text) {
        try {
            double value = Double.parseDouble(text);
            return Double.isFinite(value) && value > 0 ? Optional.of(value) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private void warn(int lineNumber, String line, String reason) {
        warnings.add(new ParseWarning(lineNumber, line, reason));
    }
}
