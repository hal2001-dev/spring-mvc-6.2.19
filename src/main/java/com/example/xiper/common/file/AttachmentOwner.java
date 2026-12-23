package com.example.xiper.common.file;

/**
 * 첨부 파일을 가진 업무가 구현한다 (빈 하나 = 서비스 하나). 구현이 없는 서비스 주소로는 첨부 API 가 열리지 않는다.
 * <pre>
 * &#64;Component
 * public class PostAttachmentOwner implements AttachmentOwner { … }
 * </pre>
 * 대상이 없거나 권한이 없으면 BusinessException 을 던진다.
 */
public interface AttachmentOwner {

    /** 화면의 서비스 ID (/actions/{serviceId}/api/files/…). */
    String serviceId();

    /** 목록 조회·다운로드 전 검사. */
    void checkReadable(long refId);

    /** 업로드·순서 변경·삭제 전 검사. */
    void checkWritable(long refId);
}
