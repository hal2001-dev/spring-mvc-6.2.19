package com.example.xiper.post.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.example.xiper.common.error.ErrorResponse;
import com.example.xiper.common.error.GlobalExceptionResolver;
import com.example.xiper.common.paging.PageResult;
import com.example.xiper.post.domain.Post;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.post.exception.ForbiddenWordException;
import com.example.xiper.post.exception.PostNotFoundException;
import com.example.xiper.post.service.PostService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class PostControllerTest {

    @Mock
    PostService postService;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PostController(postService))
                .setHandlerExceptionResolvers(new GlobalExceptionResolver(new ObjectMapper(), true, com.example.xiper.TestMessages.messageSource()))
                .setValidator(com.example.xiper.TestMessages.validator())
                .setLocaleResolver(new org.springframework.web.servlet.i18n.FixedLocaleResolver(java.util.Locale.KOREAN))
                .build();
    }

    /** 오류 화면 모델의 ErrorResponse 검사. */
    private static ResultMatcher error(Consumer<ErrorResponse> assertion) {
        return result -> assertion.accept((ErrorResponse) result.getModelAndView().getModel().get("error"));
    }

    private static Post samplePost(long id) {
        LocalDateTime now = LocalDateTime.now();
        return new Post(id, "제목", "내용", "홍길동", 0, now, now);
    }

    @Test
    void 목록() throws Exception {
        given(postService.getPage(2, "spring"))
                .willReturn(new PageResult<>(List.of(samplePost(1)), 2, 10, 11));

        mvc.perform(get("/actions/post").param("page", "2").param("keyword", "spring"))
                .andExpect(status().isOk())
                .andExpect(view().name("posts/list"))
                .andExpect(model().attributeExists("result"))
                .andExpect(model().attribute("keyword", "spring"));
    }

    @Test
    void 상세() throws Exception {
        given(postService.view(1L)).willReturn(samplePost(1));

        mvc.perform(get("/actions/post/1"))
                .andExpect(status().isOk())
                .andExpect(view().name("posts/detail"));
    }

    @Test
    void 없는_글은_404() throws Exception {
        given(postService.view(99L)).willThrow(new PostNotFoundException(99L));

        mvc.perform(get("/actions/post/99"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error/error"))
                .andExpect(error(e -> assertThat(e.code()).isEqualTo("POST_NOT_FOUND")))
                .andExpect(model().attribute("formSubmit", false));
    }

    @Test
    void form_등록중_업무오류는_오류화면에_사용자메시지() throws Exception {
        given(postService.create(any(PostForm.class))).willThrow(new ForbiddenWordException("title", "광고"));

        mvc.perform(post("/actions/post").param("title", "광고 글").param("author", "a").param("content", "c"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error/error"))
                .andExpect(error(e -> assertThat(e.message()).isEqualTo("'광고' 은(는) 게시글에 사용할 수 없는 단어입니다.")))
                .andExpect(model().attribute("formSubmit", true));
    }

    @Test
    void 숫자가_아닌_id_는_400() throws Exception {
        mvc.perform(get("/actions/post/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(error(e -> assertThat(e.code()).isEqualTo("BAD_REQUEST")));
    }

    @Test
    void Accept_json_이면_화면_URL_도_JSON_오류() throws Exception {
        given(postService.view(99L)).willThrow(new PostNotFoundException(99L));

        mvc.perform(get("/actions/post/99").accept("application/json"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    @Test
    void 등록_성공시_상세로_리다이렉트() throws Exception {
        given(postService.create(any(PostForm.class))).willReturn(7L);

        mvc.perform(post("/actions/post")
                        .param("title", "새 글")
                        .param("author", "홍길동")
                        .param("content", "내용"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/actions/post/7"))
                .andExpect(flash().attribute("messageKey", "post.created"));
    }

    @Test
    void 등록_검증실패시_폼으로() throws Exception {
        mvc.perform(post("/actions/post").param("title", " ").param("author", "").param("content", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("posts/form"))
                .andExpect(model().attributeHasFieldErrors("form", "title", "author", "content"));

        verify(postService, never()).create(any());
    }

    @Test
    void 수정() throws Exception {
        mvc.perform(put("/actions/post/3")
                        .param("title", "수정")
                        .param("author", "홍길동")
                        .param("content", "수정 내용"))
                .andExpect(redirectedUrl("/actions/post/3"));

        verify(postService).update(eq(3L), any(PostForm.class));
    }

    @Test
    void 수정_검증실패시_postId_유지() throws Exception {
        mvc.perform(put("/actions/post/3").param("title", "").param("author", "a").param("content", "c"))
                .andExpect(view().name("posts/form"))
                .andExpect(model().attribute("postId", 3L));
    }

    @Test
    void 삭제() throws Exception {
        mvc.perform(delete("/actions/post/3"))
                .andExpect(redirectedUrl("/actions/post"));
        verify(postService).delete(3L);
    }

    @Test
    void 없는_글_삭제는_404() throws Exception {
        willThrow(new PostNotFoundException(5L)).given(postService).delete(5L);

        mvc.perform(delete("/actions/post/5"))
                .andExpect(status().isNotFound());
    }
}
