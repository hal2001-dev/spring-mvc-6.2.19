package com.example.xiper.common.sftp;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.SftpATTRS;
import com.jcraft.jsch.SftpException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.SocketTimeoutException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 연결 하나에서 하는 작업들. {@link SftpClient#execute} 안에서만 쓰고 밖으로 내보내지 않는다. */
public class SftpSession {

    private static final String PART = ".part";

    private final String name;
    private final ChannelSftp channel;

    SftpSession(String name, ChannelSftp channel) {
        this.name = name;
        this.channel = channel;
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
            channel.put(in, part, ChannelSftp.OVERWRITE);
        } catch (SftpException e) {
            removeQuietly(part);
            throw failure("업로드", remote, e);
        }
        try {
            channel.rename(part, remote);
        } catch (SftpException first) {
            // 표준 SFTP 는 같은 이름이 있으면 거부한다 (OpenSSH 는 덮어씀) → 기존 파일을 지우고 다시
            if (!exists(remote)) {
                removeQuietly(part);
                throw failure("업로드", remote, first);
            }
            delete(remote);
            try {
                channel.rename(part, remote);
            } catch (SftpException e) {
                throw failure("업로드 (보낸 내용은 " + part + " 에 있음)", remote, e);
            }
        }
    }

    /** 끝까지 받은 경우에만 local 이 생긴다. 이미 있으면 덮어쓴다. */
    public void download(String remote, Path local) {
        check(remote);
        Path part = local.resolveSibling(local.getFileName() + PART);
        try {
            try (InputStream in = channel.get(remote)) {
                Files.copy(in, part, StandardCopyOption.REPLACE_EXISTING);
                Files.move(part, local, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(part);
            }
        } catch (SftpException e) {
            throw failure("다운로드", remote, e);
        } catch (IOException e) {
            throw failure("다운로드", remote, e);
        }
    }

    /** 폴더 안의 파일·폴더 (이름 순, 하위 폴더 안은 제외). */
    public List<RemoteFile> list(String dir) {
        check(dir);
        List<RemoteFile> files = new ArrayList<>();
        try {
            for (ChannelSftp.LsEntry entry : channel.ls(dir)) {
                String file = entry.getFilename();
                // 이름은 상대 서버가 준 값: 경로가 섞이면 받는 쪽 폴더를 벗어날 수 있어 버린다
                if (file.equals(".") || file.equals("..") || file.contains("/") || file.contains("\\")) {
                    continue;
                }
                SftpATTRS a = entry.getAttrs();
                files.add(new RemoteFile(file, dir.endsWith("/") ? dir + file : dir + "/" + file, a.getSize(),
                        Instant.ofEpochSecond(Integer.toUnsignedLong(a.getMTime())), a.isDir()));
            }
        } catch (SftpException e) {
            throw failure("목록", dir, e);
        }
        files.sort(Comparator.comparing(RemoteFile::name));
        return files;
    }

    public boolean exists(String remote) {
        check(remote);
        try {
            channel.stat(remote);
            return true;
        } catch (SftpException e) {
            if (e.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) {
                return false;
            }
            throw failure("확인", remote, e);
        }
    }

    /** 파일 하나 삭제. 폴더는 지우지 않는다. */
    public void delete(String remote) {
        check(remote);
        try {
            channel.rm(remote);
        } catch (SftpException e) {
            throw failure("삭제", remote, e);
        }
    }

    /** 이동·이름 변경 (예: 처리한 파일을 done 폴더로). to 가 이미 있을 때 덮어쓸지는 서버마다 다르다. */
    public void move(String from, String to) {
        check(from);
        check(to);
        try {
            channel.rename(from, to);
        } catch (SftpException e) {
            throw failure("이동", from + " → " + to, e);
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
            if (!exists(path.toString())) {
                try {
                    channel.mkdir(path.toString());
                } catch (SftpException e) {
                    throw failure("폴더 생성", path.toString(), e);
                }
            }
            path.append('/');
        }
    }

    /** JSch 는 경로의 * ? 를 여러 파일로 풀어 준다 — rm("a*") 이 여러 개를 지우지 않게 막는다. */
    private static String check(String path) {
        if (path == null || path.isBlank() || path.matches(".*[*?\\\\\\p{Cntrl}].*")) {
            throw new IllegalArgumentException("SFTP 경로에 쓸 수 없는 문자(* ? \\ 제어 문자)가 있거나 비어 있음: " + path);
        }
        return path;
    }

    private void removeQuietly(String path) {
        try {
            channel.rm(path);
        } catch (SftpException ignored) {
            // 원래 오류를 알리는 것이 먼저
        }
    }

    private SftpFailure failure(String what, String path, Exception e) {
        boolean notFound = e instanceof SftpException s && s.id == ChannelSftp.SSH_FX_NO_SUCH_FILE;
        boolean timeout = false;
        for (Throwable t = e; t != null; t = t.getCause()) {
            timeout |= t instanceof SocketTimeoutException;
        }
        return new SftpFailure(timeout, notFound, "[SFTP " + name + "] " + what + " 실패: " + path + " (" + e.getMessage() + ")", e);
    }
}
