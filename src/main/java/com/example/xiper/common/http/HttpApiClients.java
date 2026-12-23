package com.example.xiper.common.http;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 설정 http.{이름}.* 로 {@link HttpApiClient} 를 만든다 (이름마다 하나).
 * <pre>
 * public OrderSyncJob(HttpApiClients clients) { this.partner = clients.get("partner"); }   // 설정이 없으면 기동 실패
 * </pre>
 */
@Component
public class HttpApiClients {

    private final Environment env;
    private final Map<String, HttpApiClient> clients = new ConcurrentHashMap<>();

    public HttpApiClients(Environment env) {
        this.env = env;
    }

    public HttpApiClient get(String name) {
        return clients.computeIfAbsent(name, n -> {
            String p = "http." + n + ".";
            return new HttpApiClient(n, new HttpApiClient.Settings(
                    env.getRequiredProperty(p + "base-url"),
                    Duration.ofSeconds(env.getProperty(p + "connect-timeout-seconds", Integer.class, 5)),
                    Duration.ofSeconds(env.getProperty(p + "read-timeout-seconds", Integer.class, 30)),
                    env.getProperty(p + "retry-count", Integer.class, 0),
                    env.getProperty(p + "token"), env.getProperty(p + "username"), env.getProperty(p + "password")));
        });
    }
}
