package com.example.xiper.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.xiper.TestMessages;
import com.example.xiper.common.error.GlobalExceptionResolver;
import com.example.xiper.common.json.HtmlCharacterEscapes;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

class SecurityTest {

    @RestController
    static class Api {
        @PostMapping("/api/change")
        Map<String, String> change() {
            return Map.of("ok", "<b>&'");
        }
    }

    private MockMvc mvc() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.getFactory().setCharacterEscapes(new HtmlCharacterEscapes());
        return MockMvcBuilders.standaloneSetup(new Api(), new CsrfController())
                .addFilters(new SecurityHeaderFilter())
                .addInterceptors(new CsrfInterceptor())
                .setMessageConverters(new org.springframework.http.converter.json.MappingJackson2HttpMessageConverter(mapper))
                .setHandlerExceptionResolvers(new GlobalExceptionResolver(mapper, true, TestMessages.messageSource()))
                .setLocaleResolver(new FixedLocaleResolver(Locale.KOREAN))
                .build();
    }

    @Test
    void 토큰_없는_POST는_403() throws Exception {
        mvc().perform(post("/api/change"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"))
                .andExpect(jsonPath("$.message").value("보안 확인 값이 맞지 않습니다. 화면을 새로 고친 뒤 다시 시도해 주세요."));
    }

    @Test
    void 같은_세션의_토큰이면_통과_다른_값이면_거부() throws Exception {
        MockMvc mvc = mvc();
        MockHttpSession session = new MockHttpSession();
        MvcResult issued = mvc.perform(get("/api/csrf").session(session)).andReturn();
        String token = new ObjectMapper().readTree(issued.getResponse().getContentAsString()).get("token").asText();

        mvc.perform(post("/api/change").session(session).header(CsrfToken.HEADER, token)).andExpect(status().isOk());
        mvc.perform(post("/api/change").session(session).param(CsrfToken.PARAMETER, token)).andExpect(status().isOk());
        mvc.perform(post("/api/change").session(session).header(CsrfToken.HEADER, token + "x"))
                .andExpect(status().isForbidden());
        // 다른 세션(공격자)의 토큰은 소용없다
        mvc.perform(post("/api/change").session(new MockHttpSession()).header(CsrfToken.HEADER, token))
                .andExpect(status().isForbidden());
    }

    @Test
    void 보안_헤더와_CSP_nonce() throws Exception {
        MvcResult result = mvc().perform(get("/api/csrf"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();
        String csp = result.getResponse().getHeader("Content-Security-Policy");
        String nonce = (String) result.getRequest().getAttribute(SecurityHeaderFilter.NONCE_ATTRIBUTE);
        assertThat(csp).contains("script-src 'self' 'nonce-" + nonce + "'", "frame-ancestors 'none'", "object-src 'none'")
                .doesNotContain("'unsafe-inline'; script", "unsafe-eval");
        // 요청마다 다른 nonce
        String other = (String) mvc().perform(get("/api/csrf")).andReturn().getRequest()
                .getAttribute(SecurityHeaderFilter.NONCE_ATTRIBUTE);
        assertThat(other).isNotEqualTo(nonce);
    }

    @Test
    void 정적_파일은_캐시_허용() throws Exception {
        mvc().perform(get("/vendor/x.js")).andExpect(header().doesNotExist("Cache-Control"));
    }

    @Test
    void JSON의_HTML_특수문자는_유니코드_escape_값은_그대로() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        mapper.getFactory().setCharacterEscapes(new HtmlCharacterEscapes());
        String json = mapper.writeValueAsString(Map.of("v", "<script>alert('x')&</script>"));
        assertThat(json).doesNotContain("<", ">", "&", "'").contains("\\u003Cscript\\u003E");
        assertThat(new ObjectMapper().readTree(json).get("v").asText()).isEqualTo("<script>alert('x')&</script>");
    }

    @Test
    void GET_form에는_토큰을_넣지_않는다() {
        CsrfRequestDataValueProcessor processor = new CsrfRequestDataValueProcessor();
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        processor.processAction(request, "/actions/post", "get");
        assertThat(processor.getExtraHiddenFields(request)).isEmpty();
        processor.processAction(request, "/actions/post", "post");
        assertThat(processor.getExtraHiddenFields(request)).containsKey(CsrfToken.PARAMETER);
    }
}
