package com.example.xiper.common.interceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.error.GlobalExceptionResolver;
import com.example.xiper.login.controller.LoginController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class ControlInterceptorTest {

    /** 화면 컨트롤러 (뷰 이름 반환 → HTML 요청) */
    @Controller
    static class PageController {
        @GetMapping("/actions/post")
        String posts() { return "posts/list"; }
    }

    @RestController
    static class ApiController {
        @GetMapping("/actions/post/api/posts")
        String list() { return "[]"; }
    }

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PageController(), new ApiController(), new LoginController())
                .addMappedInterceptors(new String[]{"/**"}, new ControlInterceptor())
                .setHandlerExceptionResolvers(new GlobalExceptionResolver(new ObjectMapper(), false))
                .build();
    }

    private static MockHttpSession loggedIn() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(RequestContext.LOGIN_USER, "hong");
        return session;
    }

    @Test
    void 로그인_안_한_화면_요청은_원래_주소를_담아_로그인으로() throws Exception {
        mvc.perform(get("/actions/post").queryParam("page", "2"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login?redirect=%2Factions%2Fpost%3Fpage%3D2"));
    }

    @Test
    void 로그인_안_한_API_요청은_401_JSON() throws Exception {
        mvc.perform(get("/actions/post/api/posts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_REQUIRED"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
    }

    @Test
    void 로그인_안_한_AJAX_요청도_401() throws Exception {
        mvc.perform(get("/actions/post").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 로그인한_사용자는_통과() throws Exception {
        mvc.perform(get("/actions/post").session(loggedIn())).andExpect(status().isOk());
        mvc.perform(get("/actions/post/api/posts").session(loggedIn())).andExpect(status().isOk());
    }

    @Test
    void 로그인하면_원래_주소로_돌아간다() throws Exception {
        // standalone 에서는 /login 도 인터셉터 대상이라 로그인 상태로 호출해서 컨트롤러 동작만 확인
        mvc.perform(post("/login").session(loggedIn()).param("userId", "kim").param("redirect", "/actions/post?page=2"))
                .andExpect(redirectedUrl("/actions/post?page=2"));
    }

    @Test
    void 외부_주소로는_돌려보내지_않는다() {
        assertThat(ControlInterceptor.safeRedirect("/actions/batch-monitor?job=a")).isEqualTo("/actions/batch-monitor?job=a");
        assertThat(ControlInterceptor.safeRedirect("//evil.com")).isEqualTo("/actions/post");
        assertThat(ControlInterceptor.safeRedirect("/\\evil.com")).isEqualTo("/actions/post");
        assertThat(ControlInterceptor.safeRedirect("https://evil.com")).isEqualTo("/actions/post");
        assertThat(ControlInterceptor.safeRedirect("/login?redirect=/x")).isEqualTo("/actions/post");
        assertThat(ControlInterceptor.safeRedirect(null)).isEqualTo("/actions/post");
    }
}
