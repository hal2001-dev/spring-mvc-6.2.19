package com.example.xiper.common.ftp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.example.xiper.common.sftp.RemoteFile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.ftpserver.ConnectionConfigFactory;
import org.apache.ftpserver.FtpServer;
import org.apache.ftpserver.FtpServerFactory;
import org.apache.ftpserver.ftplet.DefaultFtpReply;
import org.apache.ftpserver.ftplet.DefaultFtplet;
import org.apache.ftpserver.ftplet.FtpException;
import org.apache.ftpserver.ftplet.FtpRequest;
import org.apache.ftpserver.ftplet.FtpSession;
import org.apache.ftpserver.ftplet.FtpletResult;
import org.apache.ftpserver.listener.ListenerFactory;
import org.apache.ftpserver.ssl.SslConfigurationFactory;
import org.apache.ftpserver.usermanager.impl.BaseUser;
import org.apache.ftpserver.usermanager.impl.WritePermission;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

/** 테스트 안에서 실제 FTP 서버(Apache FtpServer)를 띄워 확인. */
class FtpClientTest {

    @TempDir
    Path tmp;
    Path remote;
    Path local;
    FtpServer server;
    int port;
    boolean oldServer;      // MLST·MLSD 를 모르는 서버 흉내
    final AtomicInteger passwords = new AtomicInteger();
    final AtomicInteger protectedData = new AtomicInteger();

    @BeforeEach
    void start() throws Exception {
        remote = Files.createDirectory(tmp.resolve("remote"));
        local = Files.createDirectory(tmp.resolve("local"));
        start(null, false);
    }

    @AfterEach
    void stop() {
        server.stop();
        System.clearProperty("javax.net.ssl.trustStore");
        System.clearProperty("javax.net.ssl.trustStorePassword");
    }

    private void start(Path keystore, boolean implicit) throws Exception {
        if (server != null) {
            server.stop();
        }
        ListenerFactory listener = new ListenerFactory();
        listener.setServerAddress("127.0.0.1");
        listener.setPort(0);
        if (keystore != null) {
            SslConfigurationFactory ssl = new SslConfigurationFactory();
            ssl.setKeystoreFile(keystore.toFile());
            ssl.setKeystorePassword("changeit");
            ssl.setKeystoreType("PKCS12");
            listener.setSslConfiguration(ssl.createSslConfiguration());
            listener.setImplicitSsl(implicit);
        }
        FtpServerFactory factory = new FtpServerFactory();
        ConnectionConfigFactory connection = new ConnectionConfigFactory();
        connection.setLoginFailureDelay(0);
        factory.setConnectionConfig(connection.createConnectionConfig());
        var created = listener.createListener();
        factory.addListener("default", created);
        BaseUser user = new BaseUser();
        user.setName("u");
        user.setPassword("p");
        user.setHomeDirectory(remote.toString());
        user.setAuthorities(List.of(new WritePermission()));
        factory.getUserManager().save(user);
        factory.setFtplets(new HashMap<>(Map.of("spy", new DefaultFtplet() {
            @Override
            public FtpletResult beforeCommand(FtpSession session, FtpRequest request) throws FtpException, IOException {
                String command = request.getCommand().toUpperCase();
                if (command.equals("PASS")) {
                    passwords.incrementAndGet();
                } else if (command.equals("PROT") && "P".equals(request.getArgument())) {
                    protectedData.incrementAndGet();
                } else if (oldServer && List.of("FEAT", "MLST", "MLSD").contains(command)) {
                    session.write(new DefaultFtpReply(502, "Not implemented"));
                    return FtpletResult.SKIP;
                }
                return super.beforeCommand(session, request);
            }
        })));
        server = factory.createServer();
        server.start();
        port = created.getPort();
    }

    private FtpClient client(String... extra) {
        MockEnvironment env = new MockEnvironment().withProperty("ftp.t.host", "127.0.0.1")
                .withProperty("ftp.t.port", String.valueOf(port)).withProperty("ftp.t.username", "u")
                .withProperty("ftp.t.password", "p").withProperty("ftp.t.security", "none")
                .withProperty("ftp.t.connect-timeout-seconds", "2").withProperty("ftp.t.read-timeout-seconds", "3");
        for (int i = 0; i < extra.length; i += 2) {
            env.setProperty("ftp.t." + extra[i], extra[i + 1]);
        }
        return new FtpClients(env).get("t");
    }

    private static InputStream bytes(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }

    private void roundTrip(FtpClient c) throws IOException {
        Path source = Files.writeString(local.resolve("보고서.txt"), "내용");
        c.mkdirs("/in/2026/12");
        c.mkdirs("/in/2026/12");
        c.upload(source, "/in/2026/12/보고서.txt");
        c.upload(bytes("새 내용"), "/in/2026/12/보고서.txt");       // 덮어쓰기
        c.mkdirs("/in/2026/12/sub");

        List<RemoteFile> files = c.list("/in/2026/12");
        assertThat(files).extracting(RemoteFile::name).containsExactlyInAnyOrder("sub", "보고서.txt");   // .part 는 남지 않는다
        RemoteFile file = files.stream().filter(f -> !f.directory()).findFirst().orElseThrow();
        assertThat(file.size()).isEqualTo(10);
        c.download(file.path(), local.resolve("받음.txt"));
        assertThat(local.resolve("받음.txt")).hasContent("새 내용");

        c.move(file.path(), "/in/done.txt");
        assertThat(c.exists(file.path())).isFalse();
        assertThat(c.exists("/없음/a.txt")).isFalse();
        assertThat(c.exists("/in/done.txt")).isTrue();
        assertThat(c.exists("/in/2026/")).isTrue();
        c.delete("/in/done.txt");
        assertThat(remote.resolve("in/done.txt")).doesNotExist();
    }

    @Test
    void 올리고_보고_받고_옮기고_지운다() throws IOException {
        roundTrip(client());
        client().upload(bytes("x"), "/now.txt");
        assertThat(client().list("/").stream().filter(f -> f.name().equals("now.txt")).findFirst().orElseThrow().modifiedAt())
                .isBetween(Instant.now().minus(Duration.ofMinutes(1)), Instant.now().plusSeconds(5));
    }

    @Test
    void MLSD_를_모르는_서버는_LIST_로() throws IOException {
        oldServer = true;
        roundTrip(client());
        FtpFailure e = catchThrowableOfType(FtpFailure.class, () -> client().download("/none.txt", local.resolve("none.txt")));
        assertThat(e.isNotFound()).isTrue();
    }

    @Test
    void 여러_작업을_접속_한_번으로() {
        int count = client().execute(s -> {
            s.upload(bytes("1"), "/a");
            s.upload(bytes("1"), "/b");
            return s.list("/").size();
        });
        assertThat(count).isEqualTo(2);
        assertThat(passwords).hasValue(1);
    }

    @Test
    void FTPS_로_주고받고_파일_내용도_암호화한다() throws Exception {
        Path keystore = keystore("ip:127.0.0.1");
        trust(keystore);
        start(keystore, false);
        roundTrip(client("security", "explicit"));
        assertThat(protectedData.get()).isEqualTo(passwords.get()).isPositive();
        start(keystore, true);
        client("security", "implicit").upload(bytes("1"), "/implicit.txt");
        assertThat(remote.resolve("implicit.txt")).hasContent("1");
    }

    @Test
    void 인증서를_믿을_수_없으면_비밀번호를_보내기_전에_중단한다() throws Exception {
        start(keystore("ip:127.0.0.1"), false);
        assertThatThrownBy(() -> client("security", "explicit").list("/"))      // 모르는 발급자
                .isInstanceOf(FtpFailure.class).hasMessageContaining("접속 실패");
        Path other = keystore("dns:other.example.com");
        trust(other);
        start(other, false);
        assertThatThrownBy(() -> client("security", "explicit").list("/"))      // 다른 호스트의 인증서
                .isInstanceOf(FtpFailure.class).hasMessageContaining("접속 실패");
        start(null, false);
        assertThatThrownBy(() -> client("security", "explicit").list("/"))      // TLS 를 모르는 서버: 평문으로 넘어가지 않는다
                .isInstanceOf(FtpFailure.class).hasMessageContaining("접속 실패");
        assertThat(passwords).hasValue(0);
    }

    @Test
    void 틀린_비밀번호와_잘못된_설정() {
        assertThatThrownBy(() -> client("password", "wrong").list("/"))
                .isInstanceOf(FtpFailure.class).hasMessageContaining("530").hasMessageNotContaining("wrong");
        assertThatThrownBy(() -> client("security", "tls")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ftp.t.security");
    }

    @Test
    void 실패하면_쓰다_만_파일을_남기지_않고_접속은_계속_쓸_수_있다() throws IOException {
        InputStream broken = new InputStream() {
            int n;

            @Override
            public int read() throws IOException {
                if (n++ > 100) {
                    throw new IOException("읽기 실패");
                }
                return 1;
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                b[off] = (byte) read();
                return 1;
            }
        };
        client().execute(s -> {
            assertThatThrownBy(() -> s.upload(broken, "/x.txt")).isInstanceOf(FtpFailure.class).hasMessageContaining("읽기 실패");
            FtpFailure e = catchThrowableOfType(FtpFailure.class, () -> s.download("/none.txt", local.resolve("none.txt")));
            assertThat(e.isNotFound()).isTrue();
            assertThat(catchThrowableOfType(FtpFailure.class, () -> s.list("/none")).isNotFound()).isTrue();
            assertThat(s.list("/")).isEmpty();
            return null;
        });
        assertThat(passwords).hasValue(1);
        try (var l = Files.list(local)) {
            assertThat(l).isEmpty();
        }
    }

    @Test
    void 와일드카드와_줄바꿈은_거부한다() {
        for (String path : List.of("/a*", "/a\r\nDELE b", " ")) {
            assertThatThrownBy(() -> client().delete(path)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void 응답_없는_서버는_시간_초과() throws IOException {
        for (String security : List.of("none", "explicit", "implicit")) {
            try (ServerSocket silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
                FtpClient c = client("port", String.valueOf(silent.getLocalPort()), "security", security, "connect-timeout-seconds", "1");
                FtpFailure e = catchThrowableOfType(FtpFailure.class, () -> c.list("/"));
                assertThat(e.isTimeout()).as(security).isTrue();
            }
        }
    }

    private Path keystore(String san) throws Exception {
        Path file = tmp.resolve(san.replaceAll("\\W", "_") + ".p12");
        Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                "-genkeypair", "-alias", "ftp", "-keyalg", "RSA", "-keysize", "2048", "-dname", "CN=test", "-ext", "san=" + san,
                "-storetype", "PKCS12", "-keystore", file.toString(), "-storepass", "changeit").redirectErrorStream(true).start();
        String output = new String(p.getInputStream().readAllBytes());
        assertThat(p.waitFor()).as(output).isZero();
        return file;
    }

    /** JVM truststore 를 바꾼다. 개인키 항목은 신뢰 목록이 되지 않으므로 인증서만 꺼내 담는다. */
    private void trust(Path keystore) throws Exception {
        char[] password = "changeit".toCharArray();
        var source = java.security.KeyStore.getInstance(keystore.toFile(), password);
        var trusted = java.security.KeyStore.getInstance("PKCS12");
        trusted.load(null, null);
        trusted.setCertificateEntry("ftp", source.getCertificate("ftp"));
        Path file = tmp.resolve("trust.p12");
        try (var out = Files.newOutputStream(file)) {
            trusted.store(out, password);
        }
        System.setProperty("javax.net.ssl.trustStore", file.toString());
        System.setProperty("javax.net.ssl.trustStorePassword", "changeit");
    }
}
