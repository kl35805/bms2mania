package io.github.kl35805.bms2mania.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/** 이 컴퓨터 안에서만 동작하는 HTTP 서버로 확인한다. */
class HttpTableFetcherTest {

    private static HttpServer server;
    private static URI base;

    @BeforeAll
    static void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/start", exchange -> {
            exchange.getResponseHeaders().add("Location", "/moved/page.html");
            send(exchange, 302, new byte[0]);
        });
        server.createContext("/moved/page.html", exchange -> send(exchange, 200, utf8("<html>")));
        server.createContext("/bom.json", exchange -> send(exchange, 200,
                concat(new byte[] { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF }, utf8("[\"鷺\"]"))));
        server.createContext("/missing", exchange -> send(exchange, 404, new byte[0]));
        server.start();
        base = URI.create("http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    private static void send(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] result = new byte[a.length + b.length];
        System.arraycopy(a, 0, result, 0, a.length);
        System.arraycopy(b, 0, result, a.length, b.length);
        return result;
    }

    @Test
    void followsRedirectAndReportsFinalUri() throws IOException {
        TableFetcher.Response response = new HttpTableFetcher().fetch(base.resolve("/start"));

        assertEquals(base.resolve("/moved/page.html"), response.uri());
        assertEquals("<html>", response.body());
    }

    @Test
    void readsUtf8AndRemovesBom() throws IOException {
        assertEquals("[\"鷺\"]", new HttpTableFetcher().fetch(base.resolve("/bom.json")).body());
    }

    @Test
    void failsOnErrorStatus() {
        assertThrows(IOException.class, () -> new HttpTableFetcher().fetch(base.resolve("/missing")));
    }
}
