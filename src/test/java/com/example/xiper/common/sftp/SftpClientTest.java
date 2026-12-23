package com.example.xiper.common.sftp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.common.keyprovider.KeyPairProvider;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

/** 테스트 안에서 실제 SFTP 서버(Apache MINA SSHD)를 띄워 확인. */
class SftpClientTest {

    @TempDir
    Path tmp;
    Path remote;
    Path local;
    SshServer server;
    KeyPair userKey;
    String fingerprint;
    final AtomicInteger passwords = new AtomicInteger();

    @BeforeEach
    void start() throws Exception {
        remote = Files.createDirectory(tmp.resolve("remote"));
        local = Files.createDirectory(tmp.resolve("local"));
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair hostKey = generator.generateKeyPair();
        userKey = generator.generateKeyPair();
        fingerprint = KeyUtils.getFingerPrint(hostKey.getPublic());

        server = SshServer.setUpDefaultServer();
        server.setHost("127.0.0.1");
        server.setPort(0);
        server.setKeyPairProvider(KeyPairProvider.wrap(hostKey));
        server.setPasswordAuthenticator((user, password, session) -> {
            passwords.incrementAndGet();
            return "u".equals(user) && "p".equals(password);
        });
        server.setPublickeyAuthenticator((user, key, session) -> KeyUtils.compareKeys(key, userKey.getPublic()));
        server.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
        server.setFileSystemFactory(new VirtualFileSystemFactory(remote));
        server.start();
    }

    @AfterEach
    void stop() throws IOException {
        server.stop(true);
    }

    private SftpClient client(String... extra) {
        MockEnvironment env = new MockEnvironment().withProperty("sftp.t.host", "127.0.0.1")
                .withProperty("sftp.t.port", String.valueOf(server.getPort())).withProperty("sftp.t.username", "u")
                .withProperty("sftp.t.connect-timeout-seconds", "2");
        for (int i = 0; i < extra.length; i += 2) {
            env.setProperty("sftp.t." + extra[i], extra[i + 1]);
        }
        return new SftpClients(env).get("t");
    }

    private SftpClient client() {
        return client("password", "p", "host-key-fingerprint", "SHA256:other, " + fingerprint);
    }

    @Test
    void 올리고_보고_받고_옮기고_지운다() throws IOException {
        SftpClient c = client();
        Path source = Files.writeString(local.resolve("보고서.txt"), "내용");
        c.mkdirs("/in/2026/12");
        c.mkdirs("/in/2026/12");
        c.upload(source, "/in/2026/12/보고서.txt");
        c.upload(new ByteArrayInputStream("새 내용".getBytes("UTF-8")), "/in/2026/12/보고서.txt");   // 덮어쓰기
        c.mkdirs("/in/2026/12/sub");

        List<RemoteFile> files = c.list("/in/2026/12");
        assertThat(files).extracting(RemoteFile::name).containsExactlyInAnyOrder("sub", "보고서.txt");   // .part 는 남지 않는다
        RemoteFile file = files.stream().filter(f -> !f.directory()).findFirst().orElseThrow();
        assertThat(file.size()).isEqualTo(10);
        c.download(file.path(), local.resolve("받음.txt"));
        assertThat(local.resolve("받음.txt")).hasContent("새 내용");

        c.move(file.path(), "/in/done.txt");
        assertThat(c.exists(file.path())).isFalse();
        assertThat(c.exists("/in/done.txt")).isTrue();
        c.delete("/in/done.txt");
        assertThat(remote.resolve("in/done.txt")).doesNotExist();
        assertThat(server.getActiveSessions().size()).isLessThanOrEqualTo(1);   // 끊긴 접속은 곧 정리된다
    }

    @Test
    void 여러_작업을_접속_한_번으로() {
        passwords.set(0);
        int count = client().execute(s -> {
            s.upload(new ByteArrayInputStream(new byte[]{1}), "/a");
            s.upload(new ByteArrayInputStream(new byte[]{1}), "/b");
            return s.list("/").size();
        });
        assertThat(count).isEqualTo(2);
        assertThat(passwords).hasValue(1);
    }

    @Test
    void 호스트_키가_다르면_비밀번호를_보내기_전에_중단한다() {
        SftpClient c = client("password", "p", "host-key-fingerprint", "SHA256:AAAA");
        assertThatThrownBy(() -> c.list("/")).isInstanceOf(SftpFailure.class).hasMessageContaining("접속 실패");
        assertThat(passwords).hasValue(0);
        assertThatThrownBy(() -> client("password", "p")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("host-key-fingerprint");
    }

    @Test
    void 개인키로_접속하고_틀린_비밀번호는_실패() throws IOException {
        Path key = Files.writeString(local.resolve("id"), "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(userKey.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----\n");
        assertThat(client("private-key-file", key.toString(), "host-key-fingerprint", fingerprint).list("/")).isEmpty();
        assertThatThrownBy(() -> client("password", "wrong", "host-key-fingerprint", fingerprint).list("/"))
                .isInstanceOf(SftpFailure.class).hasMessageNotContaining("wrong");
    }

    @Test
    void 실패하면_쓰다_만_파일을_남기지_않는다() throws IOException {
        InputStream broken = new InputStream() {
            int n;

            @Override
            public int read() throws IOException {
                if (n++ > 100) {
                    throw new IOException("읽기 실패");
                }
                return 1;
            }
        };
        assertThatThrownBy(() -> client().upload(broken, "/x.txt")).isInstanceOf(SftpFailure.class);
        SftpFailure e = catchThrowableOfType(SftpFailure.class, () -> client().download("/none.txt", local.resolve("none.txt")));
        assertThat(e.isNotFound()).isTrue();
        try (var r = Files.list(remote); var l = Files.list(local)) {
            assertThat(r).isEmpty();
            assertThat(l).isEmpty();
        }
    }

    @Test
    void 와일드카드로_여러_파일을_지우지_못한다() throws IOException {
        Files.writeString(remote.resolve("a1"), "");
        Files.writeString(remote.resolve("a2"), "");
        assertThatThrownBy(() -> client().delete("/a*")).isInstanceOf(IllegalArgumentException.class);
        assertThat(client().list("/")).hasSize(2);
    }

    @Test
    void 응답_없는_서버는_시간_초과() throws IOException {
        try (ServerSocket silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            SftpClient c = client("port", String.valueOf(silent.getLocalPort()), "password", "p",
                    "host-key-fingerprint", fingerprint, "connect-timeout-seconds", "1");
            SftpFailure e = catchThrowableOfType(SftpFailure.class, () -> c.list("/"));
            assertThat(e.isTimeout()).isTrue();
        }
    }
}
