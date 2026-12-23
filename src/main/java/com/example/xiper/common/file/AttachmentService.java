package com.example.xiper.common.file;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * 첨부 파일 공통 처리: 목록·업로드·순서 변경·삭제·다운로드.
 * 디스크와 DB 를 맞추는 규칙: 업로드가 롤백되면 저장한 파일을 지우고, 삭제는 커밋된 뒤에만 파일을 지운다.
 */
@Service
@Transactional(readOnly = true)
public class AttachmentService {

    /** 컨테이너가 받는 요청 한 건의 한도 (WebAppInitializer). file.max-size-mb 는 이 값보다 클 수 없다. */
    public static final int REQUEST_LIMIT_MB = 50;
    /** attachment.file_name 길이. */
    static final int MAX_NAME = 200;

    private final AttachmentMapper mapper;
    private final FileStorage storage;
    private final Map<String, AttachmentOwner> owners;
    private final int maxCount;
    private final int maxSizeMb;
    private final List<String> extensions;

    public AttachmentService(AttachmentMapper mapper, FileStorage storage, List<AttachmentOwner> owners,
                             @Value("${file.max-count:10}") int maxCount,
                             @Value("${file.max-size-mb:10}") int maxSizeMb,
                             @Value("${file.allowed-extensions}") String extensions) {
        if (maxSizeMb < 1 || maxSizeMb > REQUEST_LIMIT_MB) {
            throw new IllegalStateException("file.max-size-mb 는 1~" + REQUEST_LIMIT_MB + " 이어야 함: " + maxSizeMb);
        }
        this.mapper = mapper;
        this.storage = storage;
        this.owners = owners.stream().collect(Collectors.toUnmodifiableMap(AttachmentOwner::serviceId, Function.identity()));
        this.maxCount = maxCount;
        this.maxSizeMb = maxSizeMb;
        this.extensions = Arrays.stream(extensions.split(",")).map(s -> s.trim().toLowerCase(Locale.ROOT))
                .filter(s -> !s.isEmpty()).toList();
    }

    public AttachmentList list(String serviceId, long refId) {
        owner(serviceId).checkReadable(refId);
        return toList(mapper.findAll(serviceId, refId));
    }

    @Transactional
    public AttachmentList upload(String serviceId, long refId, MultipartFile file, String userId) {
        owner(serviceId).checkWritable(refId);
        String name = cleanName(file.getOriginalFilename());
        if (name.isEmpty() || file.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_EMPTY, "빈 파일: " + name);
        }
        if (file.getSize() > maxSizeMb * 1024L * 1024L) {
            throw BusinessException.withMessage(ErrorCode.FILE_TOO_LARGE, "error.FILE_TOO_LARGE.max",
                    name + " " + file.getSize() + " bytes", maxSizeMb);
        }
        if (!extensions.contains(extension(name))) {
            throw BusinessException.withMessage(ErrorCode.FILE_TYPE_NOT_ALLOWED, "error.FILE_TYPE_NOT_ALLOWED.list",
                    "허용하지 않는 확장자: " + name, String.join(", ", extensions));
        }
        List<Attachment> current = mapper.findAll(serviceId, refId);
        if (current.size() >= maxCount) {
            throw BusinessException.withMessage(ErrorCode.FILE_TOO_MANY, "error.FILE_TOO_MANY.max",
                    "현재 " + current.size() + "개", maxCount);
        }
        int nextOrder = current.isEmpty() ? 1 : current.get(current.size() - 1).sortOrder() + 1;

        String storedPath;
        try (InputStream in = file.getInputStream()) {
            storedPath = storage.save(in);
        } catch (IOException e) {
            throw new UncheckedIOException("업로드 파일을 읽을 수 없음", e);
        }
        afterCompletion(false, () -> storage.delete(storedPath));
        mapper.insert(new Attachment(null, serviceId, refId, name, file.getSize(), storedPath, nextOrder, userId, null));
        return toList(mapper.findAll(serviceId, refId));
    }

    /** @param ids 새 순서의 파일 id 전체. 지금 목록과 다르면(다른 사람이 추가·삭제) 409. */
    @Transactional
    public AttachmentList reorder(String serviceId, long refId, List<Long> ids) {
        owner(serviceId).checkWritable(refId);
        List<Long> current = mapper.findAll(serviceId, refId).stream().map(Attachment::id).toList();
        if (ids == null || ids.size() != current.size() || !new HashSet<>(ids).equals(new HashSet<>(current))) {
            throw new BusinessException(ErrorCode.FILE_LIST_CHANGED, "요청 " + ids + " / 현재 " + current);
        }
        for (int i = 0; i < ids.size(); i++) {
            mapper.updateSortOrder(ids.get(i), i + 1);
        }
        return toList(mapper.findAll(serviceId, refId));
    }

    @Transactional
    public AttachmentList delete(String serviceId, long refId, long id) {
        owner(serviceId).checkWritable(refId);
        Attachment file = find(serviceId, refId, id);
        mapper.delete(id);
        afterCompletion(true, () -> storage.delete(file.storedPath()));
        return toList(mapper.findAll(serviceId, refId));
    }

    /** 대상(게시글 등)을 지울 때 그 업무의 service 가 같은 트랜잭션에서 부른다. */
    @Transactional
    public void deleteAll(String serviceId, long refId) {
        List<Attachment> files = mapper.findAll(serviceId, refId);
        if (files.isEmpty()) {
            return;
        }
        mapper.deleteAll(serviceId, refId);
        afterCompletion(true, () -> files.forEach(f -> storage.delete(f.storedPath())));
    }

    public record Download(String fileName, Path path) {
    }

    public Download download(String serviceId, long refId, long id) {
        owner(serviceId).checkReadable(refId);
        Attachment file = find(serviceId, refId, id);
        Path path = storage.resolve(file.storedPath());
        if (!Files.isRegularFile(path)) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND, "DB 에는 있으나 디스크에 없음: id=" + id);
        }
        return new Download(file.fileName(), path);
    }

    private AttachmentOwner owner(String serviceId) {
        AttachmentOwner owner = owners.get(serviceId);
        if (owner == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "첨부 파일을 쓰지 않는 서비스: " + serviceId);
        }
        return owner;
    }

    private Attachment find(String serviceId, long refId, long id) {
        return mapper.findOne(serviceId, refId, id).orElseThrow(() ->
                new BusinessException(ErrorCode.FILE_NOT_FOUND, serviceId + "/" + refId + " 의 파일 아님: id=" + id));
    }

    private AttachmentList toList(List<Attachment> files) {
        return new AttachmentList(
                files.stream().map(f -> new AttachmentList.Item(f.id(), f.fileName(), f.fileSize())).toList(),
                maxCount, maxSizeMb * 1024L * 1024L, extensions);
    }

    /** 경로·제어 문자 제거, macOS 의 분리된 한글(NFD)을 합치고, 길면 확장자를 남기고 자른다. */
    static String cleanName(String original) {
        if (original == null) {
            return "";
        }
        String name = Normalizer.normalize(original, Normalizer.Form.NFC).replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}\\p{Cf}]", "").trim();
        if (name.length() > MAX_NAME) {
            String ext = extension(name);
            String tail = ext.isEmpty() || ext.length() > 20 ? "" : "." + ext;
            name = name.substring(0, MAX_NAME - tail.length()) + tail;
        }
        return name;
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** 트랜잭션이 커밋(committed=true) 또는 롤백(false)된 뒤 실행. */
    private static void afterCompletion(boolean committed, Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if ((status == STATUS_COMMITTED) == committed) {
                    action.run();
                }
            }
        });
    }
}
