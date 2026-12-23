package com.example.xiper.common.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.xiper.common.exception.ErrorCode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.util.LinkedMultiValueMap;

/** 실제 HTTP 서버(JDK 내장)를 띄워 확인. */
class HttpApiClientTest {

    record Order(long id, String name, LocalDate date) {
    }

    HttpServer server;
    ExecutorService pool;
    final AtomicInteger calls = new AtomicInteger();
    volatile String request;
    volatile String auth;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        pool = Executors.newCachedThreadPool();
        server.setExecutor(pool);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
        pool.shutdownNow();
    }

    interface Reply {
        void send(HttpExchange exchange) throws IOException, InterruptedException;
    }

    private void on(String path, Reply reply) {
        server.createContext(path, x -> {
            calls.incrementAndGet();
            auth = x.getRequestHeaders().getFirst("Authorization");
            request = x.getRequestMethod() + " " + x.getRequestURI() + " " + x.getRequestHeaders().getFirst("Content-Type") + " "
                    + new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try (x) {
                reply.send(x);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    private static void write(HttpExchange x, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().add("Content-Type", "application/json");
        x.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        x.getResponseBody().write(bytes);
    }

    private String base() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private HttpApiClient client(String... extra) {
        MockEnvironment env = new MockEnvironment().withProperty("http.t.base-url", base() + "/v1/")
                .withProperty("http.t.read-timeout-seconds", "1");
        for (int i = 0; i < extra.length; i += 2) {
            env.setProperty("http.t." + extra[i], extra[i + 1]);
        }
        return new HttpApiClients(env).get("t");
    }

    @Test
    void 조회는_값을_인코딩하고_JSON_을_객체로() {
        on("/v1/orders", x -> write(x, 200, "[{\"id\":7,\"name\":\"가\",\"date\":\"2026-12-23\",\"extra\":1}]"));
        List<Order> list = client("token", "abc").get("/orders/{id}?q={q}", new ParameterizedTypeReference<>() { }, "a/b", "x&y=한");
        assertThat(list).containsExactly(new Order(7, "가", LocalDate.of(2026, 12, 23)));
        assertThat(request).startsWith("GET /v1/orders/a%2Fb?q=x%26y%3D%ED%95%9C ");
        assertThat(auth).isEqualTo("Bearer abc");
    }

    @Test
    void 등록은_JSON_폼은_MultiValueMap_수정_삭제() {
        on("/v1/orders", x -> write(x, 200, "DELETE".equals(x.getRequestMethod()) ? "" : "{\"id\":1}"));
        HttpApiClient c = client("username", "u", "password", "p");
        assertThat(c.post("/orders", new Order(0, "새", LocalDate.of(2026, 1, 2)), Order.class).id()).isEqualTo(1);
        assertThat(request).isEqualTo("POST /v1/orders application/json {\"id\":0,\"name\":\"새\",\"date\":\"2026-01-02\"}");
        assertThat(auth).isEqualTo("Basic dTpw");
        var form = new LinkedMultiValueMap<String, String>();
        form.add("a", "1 2");
        c.post("/orders", form, Void.class);
        assertThat(request).contains("application/x-www-form-urlencoded").endsWith("a=1+2");
        c.patch("/orders/1", new Order(1, "x", null), Order.class);
        assertThat(request).startsWith("PATCH ");
        c.delete("/orders/{id}", 3);
        assertThat(request).startsWith("DELETE /v1/orders/3");
    }

    @Test
    void 오류_응답은_상태와_본문을_담고_메시지에는_본문을_넣지_않는다() {
        on("/v1/x", x -> write(x, 422, "{\"reason\":\"홍길동\"}"));
        HttpApiException e = catchThrowableOfType(HttpApiException.class, () -> client("retry-count", "2").get("/x", String.class));
        assertThat(e.getStatus()).isEqualTo(422);
        assertThat(e.getBody()).contains("홍길동");
        assertThat(e.getMessage()).doesNotContain("홍길동").contains("422");
        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_ERROR);
        assertThat(calls).hasValue(1);
    }

    @Test
    void 재시도는_GET_의_일시_오류만() {
        on("/v1/x", x -> write(x, calls.get() < 3 ? 503 : 200, "{\"id\":9}"));
        HttpApiClient c = client("retry-count", "2");
        assertThat(c.get("/x", Order.class).id()).isEqualTo(9);
        assertThat(calls).hasValue(3);
        calls.set(0);
        assertThatThrownBy(() -> c.post("/x", "{}", Order.class)).isInstanceOf(HttpApiException.class);
        assertThat(calls).hasValue(1);
    }

    @Test
    void 시간_초과_연결_실패_해석_실패를_구분한다() {
        on("/v1/slow", x -> {
            Thread.sleep(3000);
            write(x, 200, "{}");
        });
        on("/v1/bad", x -> write(x, 200, "{oops"));
        HttpApiClient c = client("retry-count", "1");
        HttpApiException slow = catchThrowableOfType(HttpApiException.class, () -> client().get("/slow", Order.class));
        assertThat(slow.isTimeout()).isTrue();
        assertThat(slow.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_TIMEOUT);
        calls.set(0);
        assertThatThrownBy(() -> c.get("/bad", Order.class)).hasMessageContaining("해석 실패");
        assertThat(calls).hasValue(1);
        server.stop(0);
        assertThatThrownBy(() -> client().get("/x", Order.class)).hasMessageContaining("통신 실패");
    }

    @Test
    void 다른_서버로_나가지_않는다() {
        on("/v1/move", x -> {
            x.getResponseHeaders().add("Location", base() + "/other");
            x.sendResponseHeaders(302, -1);
        });
        AtomicInteger other = new AtomicInteger();
        server.createContext("/other", x -> { other.incrementAndGet(); write(x, 200, "{}"); x.close(); });
        HttpApiException e = catchThrowableOfType(HttpApiException.class, () -> client("token", "t").get("/move", String.class));
        assertThat(e.getStatus()).isEqualTo(302);
        assertThat(other).hasValue(0);
        assertThatThrownBy(() -> client().get("//evil.example/x", String.class)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client().get("http://evil.example/x", String.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 다운로드는_끝까지_받은_경우에만_파일을_만든다(@TempDir Path dir) throws IOException {
        on("/v1/ok", x -> write(x, 200, "내용"));
        on("/v1/cut", x -> {
            x.sendResponseHeaders(200, 1000);
            x.getResponseBody().write(new byte[10]);
            x.getResponseBody().flush();
            throw new IOException("끊김");
        });
        client().download("/ok", dir.resolve("a.txt"));
        assertThat(dir.resolve("a.txt")).hasContent("내용");
        assertThatThrownBy(() -> client().download("/cut", dir.resolve("b.txt"))).isInstanceOf(HttpApiException.class);
        try (var files = Files.list(dir)) {
            assertThat(files).containsExactly(dir.resolve("a.txt"));
        }
    }

    @Test
    void 설정이_없으면_바로_실패하고_이름마다_하나만_만든다() {
        HttpApiClients clients = new HttpApiClients(new MockEnvironment().withProperty("http.a.base-url", "https://a.example")
                .withProperty("http.bad.base-url", "a.example"));
        assertThat(clients.get("a")).isSameAs(clients.get("a"));
        assertThatThrownBy(() -> clients.get("none")).hasMessageContaining("http.none.base-url");
        assertThatThrownBy(() -> clients.get("bad")).isInstanceOf(IllegalStateException.class);
    }
}
