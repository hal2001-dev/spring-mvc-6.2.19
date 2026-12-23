package com.example.xiper.common.http;

import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 외부 HTTP API 호출 (Spring RestClient 를 감쌈). 여러 스레드가 함께 써도 된다. {@link HttpApiClients#get} 으로 얻는다.
 * <pre>
 * Order o = client.get("/orders/{id}", Order.class, id);
 * List&lt;Order&gt; list = client.get("/orders?from={from}", new ParameterizedTypeReference&lt;&gt;() {}, from);
 * Result r = client.post("/orders", request, Result.class);          // 객체 → JSON, MultiValueMap → form
 * </pre>
 * 값은 문자열로 이어 붙이지 말고 {자리표시}로 넘긴다 (자동 인코딩, 로그에도 값이 남지 않음).
 * 실패는 모두 {@link HttpApiException}.
 */
public class HttpApiClient {

    private static final Logger log = LoggerFactory.getLogger(HttpApiClient.class);
    private static final int MAX_ERROR_BODY = 8 * 1024;
    private static final long RETRY_WAIT_MS = 300;

    /** @param retryCount GET 이 연결 실패·502·503·504 일 때 다시 시도할 횟수. 다른 메서드는 중복 처리 위험이 있어 재시도하지 않는다 */
    public record Settings(String baseUrl, Duration connectTimeout, Duration readTimeout, int retryCount,
                           String token, String username, String password) {
        @Override
        public String toString() {      // 비밀 값이 로그에 나가지 않게
            return "Settings[" + baseUrl + "]";
        }
    }

    private final String name;
    private final int retryCount;
    private final RestClient rest;

    public HttpApiClient(String name, Settings s) {
        URI base = URI.create(s.baseUrl());
        if (base.getHost() == null || !("http".equals(base.getScheme()) || "https".equals(base.getScheme()))) {
            throw new IllegalStateException("http." + name + ".base-url 은 http(s)://호스트 형식이어야 함: " + s.baseUrl());
        }
        this.name = name;
        this.retryCount = s.retryCount();

        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)               // http:// 에서 HTTP/2 업그레이드 헤더를 싫어하는 서버가 있다
                .connectTimeout(s.connectTimeout())
                .followRedirects(HttpClient.Redirect.NEVER)         // 인증 헤더가 다른 서버로 넘어가지 않게
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(s.readTimeout());

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(s.baseUrl().replaceAll("/+$", ""))
                .requestFactory(factory)
                .messageConverters(converters -> converters.stream()
                        .filter(MappingJackson2HttpMessageConverter.class::isInstance)
                        .map(MappingJackson2HttpMessageConverter.class::cast)
                        .forEach(c -> c.setObjectMapper(Jackson2ObjectMapperBuilder.json()
                                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build())))
                .defaultStatusHandler(status -> !status.is2xxSuccessful(), (request, response) -> {
                    throw failure(request.getMethod(), response);
                });
        if (s.token() != null && !s.token().isBlank()) {
            builder.defaultHeaders(h -> h.setBearerAuth(s.token()));
        } else if (s.username() != null && !s.username().isBlank()) {
            builder.defaultHeaders(h -> h.setBasicAuth(s.username(), s.password() == null ? "" : s.password(), StandardCharsets.UTF_8));
        }
        this.rest = builder.build();
    }

    public <T> T get(String uri, Class<T> type, Object... vars) {
        return call(HttpMethod.GET, uri, () -> spec(HttpMethod.GET, uri, null, vars).retrieve().body(type));
    }

    /** 목록처럼 제네릭 타입인 응답. */
    public <T> T get(String uri, ParameterizedTypeReference<T> type, Object... vars) {
        return call(HttpMethod.GET, uri, () -> spec(HttpMethod.GET, uri, null, vars).retrieve().body(type));
    }

    public <T> T post(String uri, Object body, Class<T> type, Object... vars) {
        return send(HttpMethod.POST, uri, body, type, vars);
    }

    public <T> T put(String uri, Object body, Class<T> type, Object... vars) {
        return send(HttpMethod.PUT, uri, body, type, vars);
    }

    public <T> T patch(String uri, Object body, Class<T> type, Object... vars) {
        return send(HttpMethod.PATCH, uri, body, type, vars);
    }

    public void delete(String uri, Object... vars) {
        send(HttpMethod.DELETE, uri, null, Void.class, vars);
    }

    /** 응답 본문을 메모리에 올리지 않고 파일로. 끝까지 받은 경우에만 target 이 생긴다. */
    public void download(String uri, Path target, Object... vars) {
        Path part = target.resolveSibling(target.getFileName() + ".part");
        call(HttpMethod.GET, uri, () -> spec(HttpMethod.GET, uri, null, vars).exchange((request, response) -> {
            if (!response.getStatusCode().is2xxSuccessful()) {
                throw failure(request.getMethod(), response);
            }
            try {
                Files.copy(response.getBody(), part, StandardCopyOption.REPLACE_EXISTING);
                return Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(part);
            }
        }));
    }

    /** 요청별 헤더처럼 위 메서드로 안 되는 경우. 주소·인증·제한 시간은 그대로지만 로그·재시도·연결 오류 변환은 없다. */
    public RestClient restClient() {
        return rest;
    }

    private <T> T send(HttpMethod method, String uri, Object body, Class<T> type, Object... vars) {
        return call(method, uri, () -> {
            RestClient.ResponseSpec response = spec(method, uri, body, vars).retrieve();
            if (type == Void.class) {
                response.toBodilessEntity();
                return null;
            }
            return response.body(type);
        });
    }

    private RestClient.RequestBodySpec spec(HttpMethod method, String uri, Object body, Object... vars) {
        // 절대 주소나 //host 를 받으면 인증 정보가 다른 서버로 나간다
        if (!uri.startsWith("/") || uri.startsWith("//")) {
            throw new IllegalArgumentException("주소는 / 하나로 시작하는 경로여야 함: " + uri);
        }
        RestClient.RequestBodySpec spec = rest.method(method).uri(uri, vars);
        return body == null ? spec : spec.body(body);
    }

    private <T> T call(HttpMethod method, String uri, Supplier<T> work) {
        for (int attempt = 0; ; attempt++) {
            long start = System.nanoTime();
            HttpApiException error;
            try {
                T result = work.get();
                log.info("[HTTP {}] {} {} 성공 {}ms", name, method, uri, millis(start));
                return result;
            } catch (HttpApiException e) {
                error = e;
            } catch (RestClientException e) {
                boolean timeout = hasCause(e, HttpTimeoutException.class);
                error = new HttpApiException(timeout, "[HTTP " + name + "] " + method + " " + uri
                        + (timeout ? " 시간 초과" : hasCause(e, IOException.class) ? " 통신 실패" : " 응답 해석 실패"), e);
            }
            boolean retry = method == HttpMethod.GET && attempt < retryCount && retryable(error);
            log.warn("[HTTP {}] {} {} 실패 status={} {}ms{}", name, method, uri, error.getStatus(), millis(start), retry ? " → 재시도" : "");
            if (!retry) {
                throw error;
            }
            try {
                Thread.sleep(RETRY_WAIT_MS * (attempt + 1));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw error;
            }
        }
    }

    private static boolean retryable(HttpApiException e) {
        return switch (e.getStatus()) {
            case 502, 503, 504 -> true;
            case 0 -> hasCause(e, IOException.class);
            default -> false;
        };
    }

    private HttpApiException failure(HttpMethod method, ClientHttpResponse response) throws IOException {
        HttpStatusCode status = response.getStatusCode();
        String body;
        try (InputStream in = response.getBody()) {
            body = new String(in.readNBytes(MAX_ERROR_BODY), StandardCharsets.UTF_8);
        }
        return new HttpApiException("[HTTP " + name + "] " + method + " 응답 " + status.value(), status.value(), body);
    }

    private static boolean hasCause(Throwable e, Class<? extends Throwable> type) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            // 해석 실패(JsonProcessingException)도 IOException 이라 통신 오류에서 뺀다
            if (type.isInstance(t) && !(t instanceof com.fasterxml.jackson.core.JsonProcessingException)) {
                return true;
            }
        }
        return false;
    }

    private static long millis(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
