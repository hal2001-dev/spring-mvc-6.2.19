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
        service = new AttachmentService(mapper, storage, List.of(
                owner("post", "post", "hong"), owner("post-admin", "post", "admin")), 3, 1, "txt, PDF");
        TransactionSynchronizationManager.initSynchronization();
    }

    /** 조회는 누구나, 바꾸는 것은 editor 만. */
    private static AttachmentOwner owner(String serviceId, String storeId, String editor) {
        return new AttachmentOwner() {
            @Override
            public String serviceId() {
                return serviceId;
            }

            @Override
            public String storeId() {
                return storeId;
            }

            @Override
            public boolean allows(long refId, String userId, Action action) {
                return action == Action.READ || editor.equals(userId);
            }
        };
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
        assertCode(() -> service.upload("post", 1, file("a.txt", 0), "hong"), ErrorCode.FILE_EMPTY);
        assertCode(() -> service.upload("post", 1, file("a.txt", 1024 * 1024 + 1), "hong"), ErrorCode.FILE_TOO_LARGE);
        assertCode(() -> service.upload("post", 1, file("a.pdf.exe", 1), "hong"), ErrorCode.FILE_TYPE_NOT_ALLOWED);
        assertCode(() -> service.upload("post", 1, file("txt", 1), "hong"), ErrorCode.FILE_TYPE_NOT_ALLOWED);
        given(mapper.findAll("post", 1)).willReturn(List.of(row(1, 1, "a"), row(2, 2, "b"), row(3, 3, "c")));
        assertCode(() -> service.upload("post", 1, file("a.txt", 1), "hong"), ErrorCode.FILE_TOO_MANY);

        verify(mapper, never()).insert(any());
        assertThat(stored()).isZero();
    }

    @Test
    void 순서는_현재_목록_전체와_같을_때만_바꾼다() {
        given(mapper.findAll("post", 1)).willReturn(List.of(row(1, 1, "a"), row(2, 2, "b")));
        assertCode(() -> service.reorder("post", 1, List.of(2L), "hong"), ErrorCode.FILE_LIST_CHANGED);
        assertCode(() -> service.reorder("post", 1, List.of(2L, 2L), "hong"), ErrorCode.FILE_LIST_CHANGED);
        assertCode(() -> service.reorder("post", 1, List.of(2L, 9L), "hong"), ErrorCode.FILE_LIST_CHANGED);
        assertCode(() -> service.reorder("post", 1, null, "hong"), ErrorCode.FILE_LIST_CHANGED);
        verify(mapper, never()).updateSortOrder(anyLong(), anyInt());

        service.reorder("post", 1, List.of(2L, 1L), "hong");
        InOrder order = inOrder(mapper);
        order.verify(mapper).updateSortOrder(2, 1);
        order.verify(mapper).updateSortOrder(1, 2);
    }

    @Test
    void 삭제는_커밋된_뒤에만_파일을_지운다() throws IOException {
        String path = storage.save(new ByteArrayInputStream(new byte[]{1}));
        given(mapper.findOne("post", 1, 5)).willReturn(Optional.of(row(5, 1, path)));
        service.delete("post", 1, 5, "hong");
        finish(TransactionSynchronization.STATUS_ROLLED_BACK);
        assertThat(stored()).isEqualTo(1);
        finish(TransactionSynchronization.STATUS_COMMITTED);
        assertThat(stored()).isZero();
    }

    @Test
    void 다른_대상의_파일과_첨부를_쓰지_않는_서비스는_404() {
        given(mapper.findOne("post", 2, 5)).willReturn(Optional.empty());
        assertCode(() -> service.download("post", 2, 5, "hong"), ErrorCode.FILE_NOT_FOUND);
        assertCode(() -> service.list("batch-monitor", 1, "hong"), ErrorCode.NOT_FOUND);
    }

    @Test
    void 업무가_허용하지_않은_동작은_403_이고_목록에_가능한_동작을_알린다() {
        given(mapper.findAll("post", 1)).willReturn(List.of(row(5, 1, "a")));
        assertThat(service.list("post", 1, "hong").actions()).containsExactlyInAnyOrder(AttachmentOwner.Action.values());
        assertThat(service.list("post", 1, "kim").actions()).containsExactly(AttachmentOwner.Action.READ);

        assertCode(() -> service.upload("post", 1, file("a.txt", 1), "kim"), ErrorCode.ACCESS_DENIED);
        assertCode(() -> service.reorder("post", 1, List.of(5L), "kim"), ErrorCode.ACCESS_DENIED);
        assertCode(() -> service.delete("post", 1, 5, "kim"), ErrorCode.ACCESS_DENIED);
        assertCode(() -> service.delete("post", 1, 5, null), ErrorCode.ACCESS_DENIED);
        verify(mapper, never()).insert(any());
        verify(mapper, never()).updateSortOrder(anyLong(), anyInt());
        verify(mapper, never()).delete(anyLong());
    }

    @Test
    void 다른_화면은_같은_소속의_파일을_자기_규칙으로_다룬다() {
        given(mapper.findOne("post", 1, 5)).willReturn(Optional.of(row(5, 1, "a")));
        assertCode(() -> service.delete("post-admin", 1, 5, "hong"), ErrorCode.ACCESS_DENIED);
        service.delete("post-admin", 1, 5, "admin");
        verify(mapper).delete(5);

        service.upload("post-admin", 1, file("a.txt", 1), "admin");
        var saved = org.mockito.ArgumentCaptor.forClass(Attachment.class);
        verify(mapper).insert(saved.capture());
        assertThat(saved.getValue().serviceId()).isEqualTo("post");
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
