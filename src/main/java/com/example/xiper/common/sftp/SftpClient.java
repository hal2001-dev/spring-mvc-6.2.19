package com.example.xiper.common.sftp;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.HostKey;
import com.jcraft.jsch.HostKeyRepository;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.UserInfo;
import java.io.InputStream;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * SFTP 파일 송수신 (JSch 를 감쌈). 여러 스레드가 함께 써도 된다. {@link SftpClients#get} 으로 얻는다.
 * <pre>
 * client.upload(Path.of("a.csv"), "/in/a.csv");                 // 호출마다 접속하고 끊는다
 * client.execute(s -&gt; {                                          // 여러 작업을 접속 한 번으로
 *     for (RemoteFile f : s.list("/out")) { s.download(f.path(), dir.resolve(f.name())); s.move(f.path(), "/done/" + f.name()); }
 *     return null;
 * });
 * </pre>
 * 실패는 {@link SftpFailure}. 서버 신원(호스트 키)이 설정과 다르면 비밀번호를 보내기 전에 중단한다.
 */
public class SftpClient {

    private static final Logger log = LoggerFactory.getLogger(SftpClient.class);

    /**
     * 인증은 password 또는 privateKeyFile. 호스트 키는 hostKeyFingerprints(SHA256:…) 또는 knownHostsFile 중 하나가 필수.
     */
    public record Settings(String host, int port, String username, String password,
                           String privateKeyFile, String privateKeyPassword,
                           List<String> hostKeyFingerprints, String knownHostsFile,
                           Duration connectTimeout, Duration readTimeout) {
        @Override
        public String toString() {      // 비밀 값이 로그에 나가지 않게
            return "Settings[" + username + "@" + host + ":" + port + "]";
        }
    }

    private final String name;
    private final Settings settings;

    public SftpClient(String name, Settings settings) {
        if (settings.hostKeyFingerprints().isEmpty() && blank(settings.knownHostsFile())) {
            throw new IllegalStateException("sftp." + name + ".host-key-fingerprint 또는 known-hosts-file 이 필요함 (서버 신원 확인)."
                    + " 확인: ssh-keyscan -p " + settings.port() + " " + settings.host() + " | ssh-keygen -lf -");
        }
        if (blank(settings.password()) && blank(settings.privateKeyFile())) {
            throw new IllegalStateException("sftp." + name + ".password 또는 private-key-file 이 필요함");
        }
        this.name = name;
        this.settings = settings;
    }

    public void upload(Path local, String remote) {
        run(s -> s.upload(local, remote));
    }

    public void upload(InputStream in, String remote) {
        run(s -> s.upload(in, remote));
    }

    public void download(String remote, Path local) {
        run(s -> s.download(remote, local));
    }

    public List<RemoteFile> list(String dir) {
        return execute(s -> s.list(dir));
    }

    public boolean exists(String remote) {
        return execute(s -> s.exists(remote));
    }

    public void delete(String remote) {
        run(s -> s.delete(remote));
    }

    public void move(String from, String to) {
        run(s -> s.move(from, to));
    }

    public void mkdirs(String dir) {
        run(s -> s.mkdirs(dir));
    }

    private void run(Consumer<SftpSession> work) {
        execute(s -> {
            work.accept(s);
            return null;
        });
    }

    /** 접속 한 번으로 여러 작업. 끝나면(예외 포함) 접속을 끊는다. */
    public <T> T execute(Function<SftpSession, T> work) {
        long start = System.nanoTime();
        Session session = null;
        try {
            ChannelSftp channel;
            try {
                session = open();
                channel = (ChannelSftp) session.openChannel("sftp");
                channel.connect((int) settings.connectTimeout().toMillis());
            } catch (JSchException e) {
                throw new SftpFailure(isTimeout(e), false, "[SFTP " + name + "] 접속 실패: " + settings.host() + ":"
                        + settings.port() + " (" + e.getMessage() + ")", e);
            }
            T result = work.apply(new SftpSession(name, channel));
            log.info("[SFTP {}] 완료 {}ms", name, (System.nanoTime() - start) / 1_000_000);
            return result;
        } catch (SftpFailure e) {
            log.warn("{} {}ms", e.getMessage(), (System.nanoTime() - start) / 1_000_000);
            throw e;
        } finally {
            if (session != null) {
                session.disconnect();       // 채널도 함께 닫힌다
            }
        }
    }

    private Session open() throws JSchException {
        JSch jsch = new JSch();
        if (settings.hostKeyFingerprints().isEmpty()) {
            jsch.setKnownHosts(settings.knownHostsFile());
        } else {
            jsch.setHostKeyRepository(new FingerprintRepository(settings.hostKeyFingerprints()));
        }
        if (!blank(settings.privateKeyFile())) {
            jsch.addIdentity(settings.privateKeyFile(), settings.privateKeyPassword());
        }
        Session session = jsch.getSession(settings.username(), settings.host(), settings.port());
        if (!blank(settings.password())) {
            session.setPassword(settings.password());
        }
        session.setConfig("StrictHostKeyChecking", "yes");
        session.setConfig("PreferredAuthentications", "publickey,password,keyboard-interactive");
        session.connect((int) settings.connectTimeout().toMillis());
        try {
            session.setTimeout((int) settings.readTimeout().toMillis());
        } catch (JSchException e) {
            session.disconnect();
            throw e;
        }
        return session;
    }

    private static boolean isTimeout(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException
                    || t.getMessage() != null && t.getMessage().toLowerCase(Locale.ROOT).contains("timeout")) {
                return true;
            }
        }
        return false;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    /** 설정한 지문(SHA256:…)과 같은 호스트 키만 받는다. */
    private record FingerprintRepository(List<String> allowed) implements HostKeyRepository {

        @Override
        public int check(String host, byte[] key) {
            try {
                String actual = "SHA256:" + Base64.getEncoder().withoutPadding()
                        .encodeToString(MessageDigest.getInstance("SHA-256").digest(key));
                byte[] actualBytes = actual.getBytes(StandardCharsets.US_ASCII);
                for (String a : allowed) {
                    if (MessageDigest.isEqual(actualBytes, a.replaceAll("=+$", "").getBytes(StandardCharsets.US_ASCII))) {
                        return OK;
                    }
                }
                log.warn("SFTP 호스트 키 불일치: {} 의 지문은 {}", host, actual);
                return NOT_INCLUDED;
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override public void add(HostKey hostkey, UserInfo ui) { }
        @Override public void remove(String host, String type) { }
        @Override public void remove(String host, String type, byte[] key) { }
        @Override public String getKnownHostsRepositoryID() { return "host-key-fingerprint"; }
        @Override public HostKey[] getHostKey() { return new HostKey[0]; }
        @Override public HostKey[] getHostKey(String host, String type) { return new HostKey[0]; }
    }
}
