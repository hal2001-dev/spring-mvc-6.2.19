package com.example.board.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.board.domain.PostForm;
import com.example.board.exception.BusinessException;
import com.example.board.exception.ErrorCode;
import com.example.board.exception.PostNotFoundException;
import com.example.board.mapper.PostMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

    @Mock
    PostMapper repository;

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
}
