package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TableDownloaderTest {

    private static final String MD5 = "0123456789abcdef0123456789abcdef";
    private static final String DATA = "[{\"md5\":\"" + MD5 + "\",\"level\":\"7\",\"title\":\"t\",\"artist\":\"a\"}]";
    private static final List<TableEntry> ENTRIES = List.of(new TableEntry(MD5, null, "7", "t", "a"));

    /** 주소별 가짜 응답. 응답의 주소를 요청과 다르게 두면 리다이렉트를 흉내 낸다. */
    private final Map<URI, TableFetcher.Response> responses = new HashMap<>();
    private final TableDownloader downloader = new TableDownloader(uri -> {
        TableFetcher.Response response = responses.get(uri);
        if (response == null) {
            throw new IOException("not found: " + uri);
        }
        return response;
    });

    private void serve(String uri, String body) {
        redirect(uri, uri, body);
    }

    private void redirect(String uri, String finalUri, String body) {
        responses.put(URI.create(uri), new TableFetcher.Response(URI.create(finalUri), body));
    }

    private static String page(String headerUrl) {
        return "<html><head><meta name=\"bmstable\" content=\"" + headerUrl + "\"></head></html>";
    }

    private static String header(String dataUrl) {
        return "{\"name\":\"test\",\"data_url\":\"" + dataUrl + "\"}";
    }

    @Test
    void followsPageHeaderData() throws IOException {
        // Delayjoy처럼 '/'로 끝나는 페이지
        serve("https://example.com/dl/", page("header.json"));
        serve("https://example.com/dl/header.json", header("score.json"));
        serve("https://example.com/dl/score.json", DATA);

        assertEquals(ENTRIES, downloader.download(URI.create("https://example.com/dl/")));
    }

    @Test
    void resolvesDotPathAndRedirectedData() throws IOException {
        // Dystopia처럼 './' 경로와 다른 주소로 넘어가는 data
        serve("https://example.com/dy/dystopia.html", page("./dystopia_header.json"));
        serve("https://example.com/dy/dystopia_header.json", header("https://script.example.com/exec"));
        redirect("https://script.example.com/exec", "https://user.example.com/echo", DATA);

        assertEquals(ENTRIES, downloader.download(URI.create("https://example.com/dy/dystopia.html")));
    }

    @Test
    void resolvesAgainstFinalUri() throws IOException {
        redirect("https://old.example.com/t/table.html", "https://new.example.com/t/table.html", page("header.json"));
        serve("https://new.example.com/t/header.json", header("data.json"));
        serve("https://new.example.com/t/data.json", DATA);

        assertEquals(ENTRIES, downloader.download(URI.create("https://old.example.com/t/table.html")));
    }

    @Test
    void acceptsHeaderUrl() throws IOException {
        serve("https://example.com/st/header.json", header("score.json"));
        serve("https://example.com/st/score.json", DATA);

        assertEquals(ENTRIES, downloader.download(URI.create("https://example.com/st/header.json")));
    }

    @Test
    void findsMetaInAnyAttributeOrder() {
        assertEquals("h.json", TableDownloader.headerUrl("<META content='h.json' NAME=\"bmstable\">"));
        assertEquals("h.json", TableDownloader.headerUrl("<meta charset=utf-8><meta name=bmstable content=h.json>"));
        assertEquals("a.json?x=1&y=2",
                TableDownloader.headerUrl("<meta name=\"bmstable\" content=\"a.json?x=1&amp;y=2\">"));
    }

    @Test
    void failsWithoutMeta() {
        serve("https://example.com/none.html", "<html><meta name=\"description\" content=\"x\"></html>");

        assertThrows(IllegalArgumentException.class,
                () -> downloader.download(URI.create("https://example.com/none.html")));
    }
}
