package com.example.xiper.common.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class AttachmentServiceTest {

    @TempDir
    Path dir;
    final AttachmentMapper mapper = mock(AttachmentMapper.class);
    FileStorage storage;
    AttachmentService service;

    @BeforeEach
    void setUp() {
        storage = new FileStorage(dir.toString());
        AttachmentOwner owner = mock(AttachmentOwner.class);
        given(owner.serviceId()).willReturn("post");
        service = new AttachmentService(mapper, storage, List.of(owner), 3, 1, "txt, PDF");
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void tearDown() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    /** 트랜잭션이 끝난 것처럼 등록된 후처리를 실행. */
    private static void finish(int status) {
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(status));
    }

    private static MockMultipartFile file(String name, int size) {
        return new MockMultipartFile("file", name, "text/plain", new byte[size]);
    }

    private static Attachment row(long id, int order, String path) {
        return new Attachment(id, "post", 1, id + ".txt", 1, path, order, "hong", null);
    }

    private long stored() throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            return files.filter(Files::isRegularFile).count();
        }
    }

    private static void assertCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 업로드는_마지막_순서로_저장되고_롤백되면_파일을_지운다() throws IOException {
        given(mapper.findAll("post", 1)).willReturn(List.of(row(7, 5, "x")));
        service.upload("post", 1, file("a.TXT", 10), "hong");

        var saved = org.mockito.ArgumentCaptor.forClass(Attachment.class);
        verify(mapper).insert(saved.capture());
        assertThat(saved.getValue().sortOrder()).isEqualTo(6);
        assertThat(saved.getValue().storedPath()).doesNotContain("a.TXT").matches("\\d{4}/\\d{2}/[0-9a-f-]{36}");
        assertThat(stored()).isEqualTo(1);

        finish(TransactionSynchronization.STATUS_ROLLED_BACK);
        assertThat(stored()).isZero();
    }

    @Test
    void 제한을_넘으면_저장하지_않는다() throws IOException {
        assertCode(() -> service.upload("post", 1, file("a.txt", 0), null), ErrorCode.FILE_EMPTY);
        assertCode(() -> service.upload("post", 1, file("a.txt", 1024 * 1024 + 1), null), ErrorCode.FILE_TOO_LARGE);
        assertCode(() -> service.upload("post", 1, file("a.pdf.exe", 1), null), ErrorCode.FILE_TYPE_NOT_ALLOWED);
        assertCode(() -> service.upload("post", 1, file("txt", 1), null), ErrorCode.FILE_TYPE_NOT_ALLOWED);
        given(mapper.findAll("post", 1)).willReturn(List.of(row(1, 1, "a"), row(2, 2, "b"), row(3, 3, "c")));
        assertCode(() -> service.upload("post", 1, file("a.txt", 1), null), ErrorCode.FILE_TOO_MANY);

        verify(mapper, never()).insert(any());
        assertThat(stored()).isZero();
    }

    @Test
    void 순서는_현재_목록_전체와_같을_때만_바꾼다() {
        given(mapper.findAll("post", 1)).willReturn(List.of(row(1, 1, "a"), row(2, 2, "b")));
        assertCode(() -> service.reorder("post", 1, List.of(2L)), ErrorCode.FILE_LIST_CHANGED);
        assertCode(() -> service.reorder("post", 1, List.of(2L, 2L)), ErrorCode.FILE_LIST_CHANGED);
        assertCode(() -> service.reorder("post", 1, List.of(2L, 9L)), ErrorCode.FILE_LIST_CHANGED);
        assertCode(() -> service.reorder("post", 1, null), ErrorCode.FILE_LIST_CHANGED);
        verify(mapper, never()).updateSortOrder(anyLong(), anyInt());

        service.reorder("post", 1, List.of(2L, 1L));
        InOrder order = inOrder(mapper);
        order.verify(mapper).updateSortOrder(2, 1);
        order.verify(mapper).updateSortOrder(1, 2);
    }

    @Test
    void 삭제는_커밋된_뒤에만_파일을_지운다() throws IOException {
        String path = storage.save(new ByteArrayInputStream(new byte[]{1}));
        given(mapper.findOne("post", 1, 5)).willReturn(Optional.of(row(5, 1, path)));
        service.delete("post", 1, 5);
        finish(TransactionSynchronization.STATUS_ROLLED_BACK);
        assertThat(stored()).isEqualTo(1);
        finish(TransactionSynchronization.STATUS_COMMITTED);
        assertThat(stored()).isZero();
    }

    @Test
    void 다른_대상의_파일과_첨부를_쓰지_않는_서비스는_404() {
        given(mapper.findOne("post", 2, 5)).willReturn(Optional.empty());
        assertCode(() -> service.download("post", 2, 5), ErrorCode.FILE_NOT_FOUND);
        assertCode(() -> service.list("batch-monitor", 1), ErrorCode.NOT_FOUND);
    }

    @Test
    void 파일_이름은_경로와_제어문자를_떼고_한글을_합친다() {
        assertThat(AttachmentService.cleanName("..\\..\\C:/temp/a\r\n.txt")).isEqualTo("a.txt");
        assertThat(AttachmentService.cleanName("\u1100\u1161.txt")).isEqualTo("가.txt");
        assertThat(AttachmentService.cleanName("a\u202Etxt.pdf")).isEqualTo("atxt.pdf");
        assertThat(AttachmentService.cleanName("가".repeat(300) + ".pdf")).hasSize(200).endsWith("가.pdf");
        assertThatThrownBy(() -> storage.resolve("../secret")).isInstanceOf(IllegalArgumentException.class);
    }
}
