package com.example.xiper.post.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.xiper.common.error.GlobalExceptionResolver;
import com.example.xiper.post.domain.Post;
import com.example.xiper.post.domain.PostForm;
import com.example.xiper.post.exception.ForbiddenWordException;
import com.example.xiper.post.exception.PostNotFoundException;
import com.example.xiper.post.service.PostService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class PostApiControllerTest {

    @Mock
    PostService postService;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();
        mvc = MockMvcBuilders.standaloneSetup(new PostApiController(postService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setHandlerExceptionResolvers(new GlobalExceptionResolver(mapper, true, com.example.xiper.TestMessages.messageSource()))
                .setValidator(com.example.xiper.TestMessages.validator())
                .setLocaleResolver(new org.springframework.web.servlet.i18n.FixedLocaleResolver(java.util.Locale.KOREAN))
                .build();
    }

    @Test
    void 조회() throws Exception {
        LocalDateTime t = LocalDateTime.of(2026, 12, 22, 10, 0);
        given(postService.get(1L)).willReturn(new Post(1L, "제목", "내용", "홍길동", 3, t, t));

        mvc.perform(get("/actions/post/api/posts/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("제목"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-22T10:00:00"));
    }

    @Test
    void 없는_글은_404_JSON() throws Exception {
        given(postService.get(99L)).willThrow(new PostNotFoundException(99L));

        mvc.perform(get("/actions/post/api/posts/99"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", "application/json;charset=UTF-8"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("요청하신 게시글을 찾을 수 없습니다. 삭제되었거나 주소가 잘못되었습니다."))
                .andExpect(jsonPath("$.detail").value("post id=99 없음"))
                .andExpect(jsonPath("$.path").value("/actions/post/api/posts/99"))
                .andExpect(jsonPath("$.traceId").exists());
    }

    @Test
    void 검증_실패는_필드별_오류() throws Exception {
        mvc.perform(post("/actions/post/api/posts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"author\":\"홍길동\",\"content\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(2))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'title')].message").value("제목을 입력하세요."));
    }

    @Test
    void 업무_규칙_위반() throws Exception {
        given(postService.create(any(PostForm.class))).willThrow(new ForbiddenWordException("content", "도박"));

        mvc.perform(post("/actions/post/api/posts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"author\":\"a\",\"content\":\"도박\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("POST_FORBIDDEN_WORD"))
                .andExpect(jsonPath("$.message").value("'도박' 은(는) 게시글에 사용할 수 없는 단어입니다."));
    }

    @Test
    void 깨진_JSON_은_400() throws Exception {
        mvc.perform(post("/actions/post/api/posts").contentType(MediaType.APPLICATION_JSON).content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void 지원하지_않는_메서드는_405_와_Allow_헤더() throws Exception {
        mvc.perform(patch("/actions/post/api/posts/1"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(header().exists("Allow"));
    }

    @Test
    void 예상하지_못한_오류는_500_과_일반_메시지() throws Exception {
        willThrow(new IllegalStateException("DB 연결 끊김")).given(postService).delete(1L);

        mvc.perform(delete("/actions/post/api/posts/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."));
    }
}
