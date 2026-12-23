package com.example.xiper.common.ftp;

import java.nio.charset.Charset;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 설정 ftp.{이름}.* 로 {@link FtpClient} 를 만든다 (이름마다 하나).
 * <pre>
 * public CardFileJob(FtpClients clients) { this.card = clients.get("card"); }   // 설정이 없으면 기동 실패
 * </pre>
 */
@Component
public class FtpClients {

    private final Environment env;
    private final Map<String, FtpClient> clients = new ConcurrentHashMap<>();

    public FtpClients(Environment env) {
        this.env = env;
    }

    public FtpClient get(String name) {
        return clients.computeIfAbsent(name, n -> {
            String p = "ftp." + n + ".";
            FtpClient.Security security = security(p + "security");
            return new FtpClient(n, new FtpClient.Settings(
                    env.getRequiredProperty(p + "host"),
                    env.getProperty(p + "port", Integer.class, security == FtpClient.Security.IMPLICIT ? 990 : 21),
                    env.getRequiredProperty(p + "username"), env.getRequiredProperty(p + "password"), security,
                    Charset.forName(env.getProperty(p + "encoding", "UTF-8")),
                    Duration.ofSeconds(env.getProperty(p + "connect-timeout-seconds", Integer.class, 10)),
                    Duration.ofSeconds(env.getProperty(p + "read-timeout-seconds", Integer.class, 60))));
        });
    }

    private FtpClient.Security security(String key) {
        String value = env.getProperty(key, "explicit");
        try {
            return FtpClient.Security.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(key + " 는 explicit, implicit, none 중 하나: " + value, e);
        }
    }
}
