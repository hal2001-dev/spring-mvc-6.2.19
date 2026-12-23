package com.example.xiper.common.sftp;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 설정 sftp.{이름}.* 로 {@link SftpClient} 를 만든다 (이름마다 하나).
 * <pre>
 * public BankFileJob(SftpClients clients) { this.bank = clients.get("bank"); }   // 설정이 없으면 기동 실패
 * </pre>
 */
@Component
public class SftpClients {

    private final Environment env;
    private final Map<String, SftpClient> clients = new ConcurrentHashMap<>();

    public SftpClients(Environment env) {
        this.env = env;
    }

    public SftpClient get(String name) {
        return clients.computeIfAbsent(name, n -> {
            String p = "sftp." + n + ".";
            return new SftpClient(n, new SftpClient.Settings(
                    env.getRequiredProperty(p + "host"), env.getProperty(p + "port", Integer.class, 22),
                    env.getRequiredProperty(p + "username"), env.getProperty(p + "password"),
                    env.getProperty(p + "private-key-file"), env.getProperty(p + "private-key-password"),
                    List.of(env.getProperty(p + "host-key-fingerprint", String[].class, new String[0])),
                    env.getProperty(p + "known-hosts-file"),
                    Duration.ofSeconds(env.getProperty(p + "connect-timeout-seconds", Integer.class, 10)),
                    Duration.ofSeconds(env.getProperty(p + "read-timeout-seconds", Integer.class, 60))));
        });
    }
}
