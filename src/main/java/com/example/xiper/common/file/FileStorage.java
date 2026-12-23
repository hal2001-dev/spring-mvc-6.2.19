package com.example.xiper.common.file;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 첨부 파일 본문을 디스크에 둔다 ({file.upload-dir}/yyyy/MM/{UUID}).
 * 저장 이름은 서버가 만들고 확장자를 붙이지 않는다 — 원래 이름은 DB 에만 있다 (경로 조작·실행 파일 노출 방지).
 */
@Component
public class FileStorage {

    private static final Logger log = LoggerFactory.getLogger(FileStorage.class);

    private final Path root;

    public FileStorage(@Value("${file.upload-dir:data/files}") String uploadDir) {
        this.root = Path.of(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("첨부 파일 폴더를 만들 수 없음 (file.upload-dir): " + root, e);
        }
        log.info("첨부 파일 폴더: {}", root);
    }

    /** @return DB 에 적을 상대 경로 */
    public String save(InputStream in) {
        String relative = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM")) + "/" + UUID.randomUUID();
        Path target = resolve(relative);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(in, target);
            return relative;
        } catch (IOException e) {
            delete(relative);   // 쓰다 만 파일
            throw new UncheckedIOException("첨부 파일 저장 실패", e);
        }
    }

    public Path resolve(String relative) {
        Path path = root.resolve(relative).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("첨부 파일 폴더 밖의 경로: " + relative);
        }
        return path;
    }

    /** 실패해도 예외를 던지지 않는다 — 이미 끝난 업무를 되돌릴 이유가 아니다. 남은 파일은 로그로 찾는다. */
    public void delete(String relative) {
        try {
            Files.deleteIfExists(resolve(relative));
        } catch (IOException e) {
            log.warn("첨부 파일 삭제 실패: {} ({})", relative, e.toString());
        }
    }
}
