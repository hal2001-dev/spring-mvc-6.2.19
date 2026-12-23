package com.example.xiper.common.ftp;

import com.example.xiper.common.sftp.RemoteFile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.apache.commons.net.ftp.FTPSClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * FTP·FTPS 파일 송수신 (Commons Net 을 감쌈). 여러 스레드가 함께 써도 된다. {@link FtpClients#get} 으로 얻는다.
 * 사용법은 {@link com.example.xiper.common.sftp.SftpClient} 와 같다. SFTP(SSH, 보통 22번)와는 다른 프로토콜이다.
 * <pre>
 * client.upload(Path.of("a.csv"), "/in/a.csv");                 // 호출마다 접속하고 끊는다
 * client.execute(s -&gt; {                                          // 여러 작업을 접속 한 번으로
 *     for (RemoteFile f : s.list("/out")) { s.download(f.path(), dir.resolve(f.name())); s.move(f.path(), "/done/" + f.name()); }
 *     return null;
 * });
 * </pre>
 * 실패는 {@link FtpFailure}. FTPS 는 서버 인증서를 확인하지 못하면 비밀번호를 보내기 전에 중단한다.
 */
public class FtpClient {

    private static final Logger log = LoggerFactory.getLogger(FtpClient.class);

    public enum Security {
        /** FTPS: 21번으로 접속한 뒤 TLS 로 전환 (AUTH TLS). 서버가 지원하지 않으면 실패한다. */
        EXPLICIT,
        /** FTPS: 처음부터 TLS (보통 990번). */
        IMPLICIT,
        /** 일반 FTP: 비밀번호와 파일이 암호화되지 않는다. */
        NONE
    }

    public record Settings(String host, int port, String username, String password, Security security,
                           Charset encoding, Duration connectTimeout, Duration readTimeout) {
        @Override
        public String toString() {      // 비밀 값이 로그에 나가지 않게
            return "Settings[" + username + "@" + host + ":" + port + " " + security + "]";
        }
    }

    private final String name;
    private final Settings settings;

    public FtpClient(String name, Settings settings) {
        this.name = name;
        this.settings = settings;
        if (settings.security() == Security.NONE) {
            log.warn("[FTP {}] security=none: 비밀번호와 파일이 암호화되지 않은 채 전송됨 ({}:{})", name, settings.host(), settings.port());
        }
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

    private void run(Consumer<FtpSession> work) {
        execute(s -> {
            work.accept(s);
            return null;
        });
    }

    /** 접속 한 번으로 여러 작업. 끝나면(예외 포함) 접속을 끊는다. */
    public <T> T execute(Function<FtpSession, T> work) {
        long start = System.nanoTime();
        FTPClient ftp = create();
        try {
            try {
                open(ftp);
            } catch (IOException e) {
                throw new FtpFailure(FtpSession.isTimeout(e), false, "[FTP " + name + "] 접속 실패: " + settings.host() + ":"
                        + settings.port() + " (" + e.getMessage() + ")", e);
            }
            T result = work.apply(new FtpSession(name, ftp));
            logout(ftp);
            log.info("[FTP {}] 완료 {}ms", name, (System.nanoTime() - start) / 1_000_000);
            return result;
        } catch (FtpFailure e) {
            log.warn("{} {}ms", e.getMessage(), (System.nanoTime() - start) / 1_000_000);
            throw e;
        } finally {
            FtpSession.disconnect(ftp);
        }
    }

    private FTPClient create() {
        FTPClient ftp;
        if (settings.security() == Security.NONE) {
            ftp = new FTPClient();
        } else {
            FTPSClient ftps = new FTPSClient(settings.security() == Security.IMPLICIT);
            ftps.setTrustManager(null);                 // 기본값은 유효 기간만 본다 → JVM truststore 로 발급자까지 확인
            ftps.setEndpointCheckingEnabled(true);      // 인증서의 호스트 이름 확인
            ftp = ftps;
        }
        ftp.setControlEncoding(settings.encoding());
        ftp.setConnectTimeout((int) settings.connectTimeout().toMillis());
        ftp.setDefaultTimeout((int) settings.connectTimeout().toMillis());     // 첫 응답·TLS 협상
        ftp.setDataTimeout(settings.readTimeout());
        return ftp;
    }

    private void open(FTPClient ftp) throws IOException {
        ftp.connect(settings.host(), settings.port());
        require(FTPReply.isPositiveCompletion(ftp.getReplyCode()), ftp);
        ftp.setSoTimeout((int) settings.readTimeout().toMillis());
        require(ftp.login(settings.username(), settings.password()), ftp);
        if (ftp instanceof FTPSClient ftps) {           // 파일 내용도 암호화
            ftps.execPBSZ(0);
            ftps.execPROT("P");
        }
        if (StandardCharsets.UTF_8.equals(settings.encoding())) {
            ftp.sendCommand("OPTS", "UTF8 ON");         // 필요한 서버(IIS 등)만 쓴다. 모르는 서버는 거절하고 만다
        }
        require(ftp.setFileType(FTP.BINARY_FILE_TYPE), ftp);
        ftp.enterLocalPassiveMode();
    }

    private static void require(boolean ok, FTPClient ftp) throws IOException {
        if (!ok) {
            throw new IOException(FtpSession.reply(ftp));
        }
    }

    private static void logout(FTPClient ftp) {
        try {
            if (ftp.isConnected()) {
                ftp.logout();
            }
        } catch (IOException ignored) {
            // 작업은 이미 끝났다
        }
    }
}
