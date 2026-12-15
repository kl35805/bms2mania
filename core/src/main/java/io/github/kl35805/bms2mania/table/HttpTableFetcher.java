package io.github.kl35805.bms2mania.table;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * JDK {@link HttpClient}로 난이도표를 받는다.
 * <ul>
 * <li>리다이렉트를 따라간다. Dystopia·Delayjoy의 data는 Google Apps Script 주소라 다른 주소로
 * 넘어간다.</li>
 * <li>본문은 UTF-8로 읽고, 앞에 BOM이 있으면 지운다.</li>
 * <li>200이 아닌 응답은 실패로 본다.</li>
 * </ul>
 */
public final class HttpTableFetcher implements TableFetcher {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(TIMEOUT)
            .build();

    @Override
    public Response fetch(URI uri) throws IOException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(TIMEOUT)
                .header("User-Agent", "bms2mania")
                .GET()
                .build();
        HttpResponse<byte[]> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted: " + uri, e);
        }
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + ": " + response.uri());
        }
        return new Response(response.uri(), decode(response.body()));
    }

    /** UTF-8로 읽고 앞의 BOM을 지운다. */
    static String decode(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }
}
