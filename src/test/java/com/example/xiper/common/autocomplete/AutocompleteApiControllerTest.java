package com.example.xiper.common.autocomplete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.xiper.TestMessages;
import com.example.xiper.common.RequestContext;
import com.example.xiper.common.error.GlobalExceptionResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AutocompleteApiControllerTest {

    /** 결과가 항상 요청한 만큼 있는 검색 대상. 서비스 "closed" 에서는 못 쓴다. */
    static class Users implements AutocompleteSource {
        final List<String> calls = new ArrayList<>();

        @Override public String id() { return "users"; }
        @Override public List<String> fields() { return List.of("userName", "email"); }
        @Override public boolean allows(String serviceId, String userId) { return !serviceId.equals("closed") && "hong".equals(userId); }

        @Override
        public List<AutocompleteItem> search(String keyword, int limit) {
            calls.add(keyword + ":" + limit);
            return IntStream.range(0, Math.min(limit, 20))
                    .mapToObj(i -> AutocompleteItem.of(i, "이름" + i).with("userName", "이름" + i).with("email", null).with("secret", "비밀"))
                    .toList();
        }
    }

    final Users users = new Users();
    final MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new AutocompleteApiController(new AutocompleteService(List.of(users), TestMessages.messageSource())))
            .setHandlerExceptionResolvers(new GlobalExceptionResolver(new ObjectMapper().findAndRegisterModules(), true, TestMessages.messageSource()))
            .build();

    private static MockHttpServletRequestBuilder request(String service, String source) {
        return get("/actions/" + service + "/api/autocomplete/" + source).locale(Locale.KOREAN).sessionAttr(RequestContext.LOGIN_USER, "hong");
    }

    @Test
    void 화면이_고른_항목만_고른_순서로_준다() throws Exception {
        mvc.perform(request("post", "users").param("q", " 이 ").param("fields", "email,userName").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.columns[*].field", contains("email", "userName")))
                .andExpect(jsonPath("$.columns[1].label").value("이름"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[1].value").value("1"))
                .andExpect(jsonPath("$.items[1].text").value("이름1"))
                .andExpect(jsonPath("$.items[1].fields.length()").value(2))
                .andExpect(jsonPath("$.more").value(true));
        assertThat(users.calls).containsExactly("이:3");
    }

    @Test
    void 항목을_고르지_않으면_선언한_항목_전부() throws Exception {
        mvc.perform(request("post", "users").param("q", "이").param("fields", "").param("limit", "30"))
                .andExpect(jsonPath("$.columns[*].field", contains("userName", "email")))
                .andExpect(jsonPath("$.items[0].fields.secret").doesNotExist())
                .andExpect(jsonPath("$.more").value(false));
    }

    @Test
    void 선언하지_않은_항목_없는_대상_권한_없음은_거부한다() throws Exception {
        mvc.perform(request("post", "users").param("q", "이").param("fields", "secret")).andExpect(status().isBadRequest());
        mvc.perform(request("post", "none").param("q", "이")).andExpect(status().isNotFound());
        mvc.perform(request("closed", "users").param("q", "이")).andExpect(status().isForbidden());
        assertThat(users.calls).isEmpty();
    }

    @Test
    void 빈_검색어는_찾지_않고_건수는_상한이_있다() throws Exception {
        mvc.perform(request("post", "users").param("q", "  ")).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(request("post", "users").param("q", "이").param("limit", "100000"));
        assertThat(users.calls).containsExactly("이:" + (AutocompleteService.MAX_LIMIT + 1));
    }

    @Test
    void id_가_겹치면_기동_실패() {
        assertThatThrownBy(() -> new AutocompleteService(List.of(new Users(), new Users()), TestMessages.messageSource()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("users");
    }
}
