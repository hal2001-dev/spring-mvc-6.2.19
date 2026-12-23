package com.example.xiper.common.file;

import java.time.LocalDateTime;

/** attachment 한 행. storedPath 는 서버 내부 정보라 화면에는 {@link AttachmentList.Item} 만 내려 준다. */
public record Attachment(
        Long id,
        String serviceId,
        long refId,
        String fileName,
        long fileSize,
        String storedPath,
        int sortOrder,
        String createdBy,
        LocalDateTime createdAt) {
}
