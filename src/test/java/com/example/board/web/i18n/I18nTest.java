package com.example.board.web.i18n;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.example.board.TestMessages;
import com.example.board.common.code.CodeService;
import com.example.board.common.i18n.Messages;
import com.example.board.domain.PostForm;
import com.example.board.exception.ForbiddenWordException;
import com.example.board.exception.PostNotFoundException;
import com.example.board.service.PostService;
import com.example.board.web.api.PostApiController;
import com.example.board.web.error.GlobalExceptionResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;

/** 다국어: ?lang=en → 쿠키 저장 → 오류 메시지·검증 메시지·코드 이름이 영어로. 키가 없으면 한국어로 대체. */
class I18nTest {

    private final PostService postService = Mockito.mock(PostService.class);
    private final MockMvc mvc = build();

    private MockMvc build() {
        ObjectMapper mapper = Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();
        CookieLocaleResolver localeResolver = new CookieLocaleResolver("lang");
        localeResolver.setDefaultLocale(Locale.KOREAN);
        return MockMvcBuilders.standaloneSetup(new PostApiController(postService))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setHandlerExceptionResolvers(new GlobalExceptionResolver(mapper, true, TestMessages.messageSource()))
                .setValidator(TestMessages.validator())
                .setLocaleResolver(localeResolver)
                .addInterceptors(new SupportedLocaleChangeInterceptor())
                .build();
    }

    @AfterEach
    void reset() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void 기본은_한국어() throws Exception {
        given(postService.get(9L)).willThrow(new PostNotFoundException(9L));
        mvc.perform(get("/actions/post/api/posts/9"))
                .andExpect(jsonPath("$.message").value("요청하신 게시글을 찾을 수 없습니다. 삭제되었거나 주소가 잘못되었습니다."));
    }

    @Test
    void lang_en_이면_영어_그리고_쿠키에_저장() throws Exception {
        given(postService.get(9L)).willThrow(new PostNotFoundException(9L));
        mvc.perform(get("/actions/post/api/posts/9").param("lang", "en"))
                .andExpect(cookie().value("lang", "en"))
                .andExpect(jsonPath("$.message").value(
                        "The post could not be found. It may have been deleted or the address is wrong."));
        mvc.perform(get("/actions/post/api/posts/9").cookie(new jakarta.servlet.http.Cookie("lang", "en")))
                .andExpect(jsonPath("$.message").value(
                        "The post could not be found. It may have been deleted or the address is wrong."));
    }

    @Test
    void 지원하지_않는_언어는_기본_한국어() throws Exception {
        given(postService.get(9L)).willThrow(new PostNotFoundException(9L));
        mvc.perform(get("/actions/post/api/posts/9").param("lang", "fr"))
                .andExpect(jsonPath("$.message").value("요청하신 게시글을 찾을 수 없습니다. 삭제되었거나 주소가 잘못되었습니다."));
    }

    @Test
    void 검증_메시지와_인자가_있는_업무_메시지도_영어() throws Exception {
        mvc.perform(post("/actions/post/api/posts").param("lang", "en").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"author\":\"" + "가".repeat(51) + "\",\"content\":\"c\"}"))
                .andExpect(jsonPath("$.message").value("Please check your input."))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'title')].message").value("Please enter a title."))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'author')].message")
                        .value("The author must be 50 characters or fewer."));   // {max} 치환

        given(postService.create(any(PostForm.class))).willThrow(new ForbiddenWordException("title", "spam"));
        mvc.perform(post("/actions/post/api/posts").param("lang", "en").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"t\",\"author\":\"a\",\"content\":\"c\"}"))
                .andExpect(jsonPath("$.message").value("'spam' cannot be used in posts."));   // '' → '
    }

    @Test
    void 공통코드_이름과_JS_문구() {
        CodeService codes = new CodeService(TestMessages.messageSource());
        Messages messages = new Messages(TestMessages.messageSource());

        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThat(codes.label("REGION", "SEOUL")).isEqualTo("Seoul");
        assertThat(codes.label("INTEREST", "JAVA")).isEqualTo("Java");      // 영어 파일에 없으면 기본 파일 값
        assertThat(messages.js()).containsEntry("js.ok", "OK").allSatisfy((k, v) -> assertThat(k).startsWith("js."));

        LocaleContextHolder.setLocale(Locale.KOREAN);
        assertThat(codes.label("REGION", "SEOUL")).isEqualTo("서울");
        assertThat(messages.js()).containsEntry("js.ok", "확인").doesNotContainKey("error.INTERNAL_ERROR");
        assertThat(codes.contains("REGION", "SEOUL")).isTrue();
    }
}
