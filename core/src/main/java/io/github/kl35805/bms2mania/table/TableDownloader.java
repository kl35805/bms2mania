package io.github.kl35805.bms2mania.table;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 난이도표 하나를 받는다: 페이지 → {@code <meta name="bmstable">} → header → data.
 * <p>
 * 첫 응답이 JSON이면 header로 보고 바로 data로 넘어가므로, 페이지 주소와 header 주소를 모두 받을 수 있다.
 * 상대 경로는 앞 단계의 최종 주소(리다이렉트 후)를 기준으로 해석한다.
 */
public final class TableDownloader {

    private static final Pattern META = Pattern.compile("<meta\\b[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTRIBUTE = Pattern
            .compile("([\\w-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'>]+))");

    private final TableFetcher fetcher;

    public TableDownloader(TableFetcher fetcher) {
        this.fetcher = Objects.requireNonNull(fetcher);
    }

    /**
     * 페이지나 header 주소에서 시작해 표 항목을 받는다.
     *
     * @throws IOException              받지 못한 경우
     * @throws IllegalArgumentException 받은 내용이 표 형식이 아닌 경우
     */
    public List<TableEntry> download(URI start) throws IOException {
        TableFetcher.Response first = fetcher.fetch(start);
        TableFetcher.Response header = isJson(first.body())
                ? first
                : fetcher.fetch(resolve(first.uri(), headerUrl(first.body())));
        String dataUrl = TableParser.parseHeader(header.body()).dataUrl();
        TableFetcher.Response data = fetcher.fetch(resolve(header.uri(), dataUrl));
        return TableParser.parseData(data.body());
    }

    private static boolean isJson(String body) {
        return body.stripLeading().startsWith("{");
    }

    /** HTML의 {@code <meta name="bmstable" content="...">} 값. 없으면 예외. */
    static String headerUrl(String html) {
        Matcher meta = META.matcher(html);
        while (meta.find()) {
            String name = null;
            String content = null;
            Matcher attribute = ATTRIBUTE.matcher(meta.group());
            while (attribute.find()) {
                String key = attribute.group(1).toLowerCase(Locale.ROOT);
                String value = attribute.group(2) != null ? attribute.group(2)
                        : attribute.group(3) != null ? attribute.group(3) : attribute.group(4);
                if (key.equals("name")) {
                    name = value;
                } else if (key.equals("content")) {
                    content = value;
                }
            }
            if ("bmstable".equalsIgnoreCase(name) && content != null && !content.isBlank()) {
                return content.strip().replace("&amp;", "&");
            }
        }
        throw new IllegalArgumentException("page has no bmstable meta");
    }

    private static URI resolve(URI base, String reference) {
        return base.resolve(reference.strip());
    }
}
