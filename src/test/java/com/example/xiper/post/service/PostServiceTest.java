package com.example.xiper.post.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import com.example.xiper.common.file.AttachmentService;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.post.exception.PostNotFoundException;
import com.example.xiper.post.mapper.PostMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    PostMapper repository;

    @Mock
    AttachmentService attachments;

    @InjectMocks
    PostService service;

    private static PostForm form(String title, String content) {
        PostForm form = new PostForm();
        form.setTitle(title);
        form.setAuthor("홍길동");
        form.setContent(content);
        return form;
    }

    @Test
    void 금지어가_있으면_저장하지_않는다() {
        assertThatThrownBy(() -> service.create(form("정상 제목", "광고 문의 주세요")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.POST_FORBIDDEN_WORD);

        verify(repository, never()).insert(any());
    }

    @Test
    void 없는_글_수정은_PostNotFoundException() {
        assertThatThrownBy(() -> service.update(9L, form("제목", "내용")))
                .isInstanceOf(PostNotFoundException.class)
                .hasMessageContaining("id=9");
    }

    @Test
    void 글을_지우면_첨부도_지운다() {
        org.mockito.BDDMockito.given(repository.delete(3L)).willReturn(1);
        service.delete(3L);
        verify(attachments).deleteAll("post", 3L);
    }
}
