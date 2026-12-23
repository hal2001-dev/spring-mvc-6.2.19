package com.example.xiper.common.ftp;

import com.example.xiper.common.sftp.RemoteFile;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPReply;
import org.apache.commons.net.ftp.parser.ParserInitializationException;

/** 연결 하나에서 하는 작업들. {@link FtpClient#execute} 안에서만 쓰고 밖으로 내보내지 않는다. */
public class FtpSession {

    private static final String PART = ".part";

    private final String name;
    private final FTPClient ftp;

    FtpSession(String name, FTPClient ftp) {
        this.name = name;
        this.ftp = ftp;
    }

    public void upload(Path local, String remote) {
        try (InputStream in = Files.newInputStream(local)) {
            upload(in, remote);
        } catch (IOException e) {
            throw new UncheckedIOException("보낼 파일을 읽을 수 없음: " + local, e);
        }
    }

    /** remote.part 로 보낸 뒤 이름을 바꾼다 — 상대가 쓰다 만 파일을 가져가지 않게. 이미 있으면 덮어쓴다. */
    public void upload(InputStream in, String remote) {
        String part = check(remote) + PART;
        try {
            OutputStream out = ftp.storeFileStream(part);
            if (out == null) {
                throw new Rejected(ftp);
            }
            try (out) {
                in.transferTo(out);
            } catch (IOException e) {
                endTransfer(e);
                throw e;
            }
            require(ftp.completePendingCommand());
        } catch (IOException e) {
            removeQuietly(part);
            throw failure("업로드", remote, e);
        }
        try {
            if (ftp.rename(part, remote)) {
                return;
            }
            // 같은 이름이 있으면 거부하는 서버 → 기존 파일을 지우고 다시
            Rejected first = new Rejected(ftp);
            if (!probe(remote)) {
                removeQuietly(part);
                throw first;
            }
            require(ftp.deleteFile(remote));
            require(ftp.rename(part, remote));
        } catch (IOException e) {
            throw failure("업로드 (보낸 내용이 " + part + " 에 남았을 수 있음)", remote, e);
        }
    }

    /** 끝까지 받은 경우에만 local 이 생긴다. 이미 있으면 덮어쓴다. */
    public void download(String remote, Path local) {
        check(remote);
        Path part = local.resolveSibling(local.getFileName() + PART);
        try {
            try {
                InputStream in = ftp.retrieveFileStream(remote);
                if (in == null) {
                    throw new Rejected(ftp);
                }
                try (in) {
                    Files.copy(in, part, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    endTransfer(e);
                    throw e;
                }
                require(ftp.completePendingCommand());      // 중간에 끊긴 전송은 여기서 드러난다
                Files.move(part, local, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(part);
            }
        } catch (IOException e) {
            throw failure("다운로드", remote, e);
        }
    }

    /** 폴더 안의 파일·폴더 (이름 순, 하위 폴더 안은 제외). */
    public List<RemoteFile> list(String dir) {
        check(dir);
        List<RemoteFile> files = new ArrayList<>();
        try {
            for (FTPFile f : entries(dir)) {
                String file = f.getName();
                // 이름은 상대 서버가 준 값: 경로가 섞이면 받는 쪽 폴더를 벗어날 수 있어 버린다
                if (file == null || file.equals(".") || file.equals("..") || file.contains("/") || file.contains("\\")) {
                    continue;
                }
                Instant modified = f.getTimestamp() == null ? null : f.getTimestamp().toInstant();
                files.add(new RemoteFile(file, dir.endsWith("/") ? dir + file : dir + "/" + file, f.getSize(),
                        modified, f.isDirectory()));
            }
            if (files.isEmpty() && !probe(dir)) {       // 없는 폴더를 "빈 목록, 성공" 으로 답하는 서버가 있다
                throw new FtpFailure(false, true, "[FTP " + name + "] 목록 실패: " + dir + " (폴더 없음)", null);
            }
        } catch (IOException e) {
            throw failure("목록", dir, e);
        }
        files.sort(Comparator.comparing(RemoteFile::name));
        return files;
    }

    public boolean exists(String remote) {
        check(remote);
        try {
            return probe(remote);
        } catch (IOException e) {
            throw failure("확인", remote, e);
        }
    }

    /** 파일 하나 삭제. 폴더는 지우지 않는다. */
    public void delete(String remote) {
        check(remote);
        try {
            require(ftp.deleteFile(remote));
        } catch (IOException e) {
            throw failure("삭제", remote, e);
        }
    }

    /** 이동·이름 변경 (예: 처리한 파일을 done 폴더로). to 가 이미 있을 때 덮어쓸지는 서버마다 다르다. */
    public void move(String from, String to) {
        check(from);
        check(to);
        try {
            require(ftp.rename(from, to));
        } catch (IOException e) {
            throw failure("이동 (→ " + to + ")", from, e);
        }
    }

    /** 없는 상위 폴더까지 만든다. 이미 있으면 그대로. */
    public void mkdirs(String dir) {
        check(dir);
        StringBuilder path = new StringBuilder(dir.startsWith("/") ? "/" : "");
        for (String segment : dir.split("/")) {
            if (segment.isEmpty()) {
                continue;
            }
            path.append(segment);
            try {
                if (!probe(path.toString())) {
                    require(ftp.makeDirectory(path.toString()));
                }
            } catch (IOException e) {
                throw failure("폴더 생성", path.toString(), e);
            }
            path.append('/');
        }
    }

    /** 목록. MLSD(시각이 UTC 로 정확)를 지원하지 않는 서버만 LIST. */
    private FTPFile[] entries(String dir) throws IOException {
        try {
            FTPFile[] files = ftp.hasFeature("MLST") ? ftp.mlistDir(dir) : ftp.listFiles(dir);
            require(FTPReply.isPositiveCompletion(ftp.getReplyCode()));      // 거절돼도 빈 배열이 온다
            return files;
        } catch (ParserInitializationException e) {
            throw new IOException("목록 형식을 알 수 없는 서버: " + e.getMessage(), e);
        }
    }

    /** FTP 에는 "없음" 응답이 따로 없다 (550 은 권한 없음도 포함) → 상위 폴더 목록에 이름이 있는지 본다. */
    private boolean probe(String remote) throws IOException {
        String path = remote.replaceAll("/+$", "");
        if (path.isEmpty()) {
            return true;
        }
        if (ftp.hasFeature("MLST") && ftp.mlistFile(path) != null) {
            return true;
        }
        int slash = path.lastIndexOf('/');
        String parent = slash < 0 ? "." : slash == 0 ? "/" : path.substring(0, slash);
        String file = path.substring(slash + 1);
        try {
            for (FTPFile f : entries(parent)) {
                if (file.equals(f.getName())) {
                    return true;
                }
            }
            return false;
        } catch (Rejected e) {
            if (e.unavailable() && !parent.equals("/") && !parent.equals(".") && !probe(parent)) {
                return false;       // 상위 폴더부터 없음
            }
            throw e;
        }
    }

    /** 줄바꿈은 다른 FTP 명령을 끼워 넣을 수 있고, * ? 는 서버가 여러 파일로 풀 수 있다. */
    private static String check(String path) {
        if (path == null || path.isBlank() || path.matches("(?s).*[*?\\\\\\p{Cntrl}].*")) {
            throw new IllegalArgumentException("FTP 경로에 쓸 수 없는 문자(* ? \\ 제어 문자)가 있거나 비어 있음: " + path);
        }
        return path;
    }

    /** 전송이 중간에 실패한 뒤 서버의 마무리 응답을 읽어 둔다. 남겨 두면 다음 명령의 응답으로 잘못 읽힌다. */
    private void endTransfer(IOException cause) {
        if (isTimeout(cause)) {
            disconnect(ftp);
            return;
        }
        try {
            ftp.completePendingCommand();
        } catch (IOException e) {
            disconnect(ftp);
        }
    }

    private void removeQuietly(String path) {
        try {
            if (ftp.isConnected()) {
                ftp.deleteFile(path);
            }
        } catch (IOException e) {
            disconnect(ftp);        // 원래 오류를 알리는 것이 먼저
        }
    }

    private void require(boolean ok) throws Rejected {
        if (!ok) {
            throw new Rejected(ftp);
        }
    }

    private FtpFailure failure(String what, String path, IOException e) {
        boolean notFound = false;
        if (e instanceof Rejected r && r.unavailable()) {
            try {
                notFound = !probe(path);
            } catch (IOException ignored) {
                // 확인할 수 없으면 "없음" 이라고 하지 않는다
            }
        }
        boolean timeout = isTimeout(e);
        if (timeout) {
            disconnect(ftp);        // 늦게 온 응답이 다음 명령의 응답으로 읽히지 않게
        }
        return new FtpFailure(timeout, notFound, "[FTP " + name + "] " + what + " 실패: " + path + " (" + e.getMessage() + ")", e);
    }

    static boolean isTimeout(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }

    static String reply(FTPClient ftp) {
        String reply = ftp.getReplyString();
        return reply == null ? "응답 없음" : reply.trim();
    }

    static void disconnect(FTPClient ftp) {
        try {
            ftp.disconnect();
        } catch (IOException ignored) {
            // 이미 끊김
        }
    }

    /** 서버가 명령을 거절함 (연결은 정상). */
    private static class Rejected extends IOException {

        private final int code;

        Rejected(FTPClient ftp) {
            super(reply(ftp));
            this.code = ftp.getReplyCode();
        }

        boolean unavailable() {
            return code == FTPReply.FILE_UNAVAILABLE || code == FTPReply.FILE_ACTION_NOT_TAKEN
                    || code == FTPReply.SYNTAX_ERROR_IN_ARGUMENTS;
        }
    }
}
