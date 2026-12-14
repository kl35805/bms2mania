package io.github.kl35805.bms2mania.table;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 난이도표 header·data JSON 해석.
 * <p>
 * 필요한 키만 읽고 나머지는 무시한다. 표마다 쓰지 않는 키나 의미 없는 키가 섞여 있다.
 * <ul>
 * <li>해시는 키 이름이 아니라 길이로 구분한다. md5 칸에 SHA-256을 적은 표가 있다.</li>
 * <li>레벨은 숫자로 와도 문자열로 다룬다. {@code "？"}처럼 숫자가 아닌 레벨도 있다.</li>
 * <li>해시나 레벨이 없는 항목은 건너뛴다.</li>
 * </ul>
 */
public final class TableParser {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private TableParser() {
    }

    /**
     * header JSON.
     *
     * @param name    표 이름
     * @param dataUrl data JSON 주소 (상대 경로일 수 있음)
     */
    public record Header(String name, String dataUrl) {

        public Header {
            Objects.requireNonNull(name);
            Objects.requireNonNull(dataUrl);
        }
    }

    /** header JSON을 읽는다. {@code data_url}이 없으면 예외를 던진다. */
    public static Header parseHeader(String json) {
        JsonNode root = read(json);
        String dataUrl = text(root, "data_url");
        if (dataUrl.isEmpty()) {
            throw new IllegalArgumentException("header has no data_url");
        }
        return new Header(text(root, "name"), dataUrl);
    }

    /** data JSON(채보 배열)을 읽는다. 최상위가 배열이 아니면 예외를 던진다. */
    public static List<TableEntry> parseData(String json) {
        JsonNode root = read(json);
        if (!root.isArray()) {
            throw new IllegalArgumentException("data is not an array");
        }
        List<TableEntry> entries = new ArrayList<>();
        for (JsonNode node : root) {
            TableEntry entry = entry(node);
            if (entry != null) {
                entries.add(entry);
            }
        }
        return entries;
    }

    /** 항목 하나. 해시나 레벨이 없으면 {@code null}. */
    private static TableEntry entry(JsonNode node) {
        if (!node.isObject()) {
            return null;
        }
        String md5 = null;
        String sha256 = null;
        for (String key : List.of("md5", "sha256")) {
            String hash = text(node, key).toLowerCase(Locale.ROOT);
            if (isHex(hash, 32)) {
                md5 = hash;
            } else if (isHex(hash, 64)) {
                sha256 = hash;
            }
        }
        String level = text(node, "level");
        if ((md5 == null && sha256 == null) || level.isEmpty()) {
            return null;
        }
        return new TableEntry(md5, sha256, level, text(node, "title"), text(node, "artist"));
    }

    private static JsonNode read(String json) {
        try {
            return MAPPER.readTree(json);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("invalid JSON", e);
        }
    }

    /** 문자열이나 숫자 값을 앞뒤 공백 없이 읽는다. 없거나 다른 형식이면 빈 문자열. */
    private static String text(JsonNode node, String key) {
        JsonNode value = node.path(key);
        return value.isString() || value.isNumber() ? value.asString().strip() : "";
    }

    private static boolean isHex(String text, int length) {
        return text.length() == length && text.chars().allMatch(c -> c >= '0' && c <= '9' || c >= 'a' && c <= 'f');
    }
}
