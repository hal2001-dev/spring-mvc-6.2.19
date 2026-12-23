package com.example.board.web.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.board.common.RequestContext;
import com.example.board.common.service.ServiceId;
import com.example.board.common.service.ServicePaths;
import com.example.board.common.service.ServiceRequest;
import com.example.board.exception.BusinessException;
import com.example.board.exception.ErrorCode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

/** URL 규칙 {contextRoot}/actions/{서비스ID}/... 과 서비스 권한 호출. */
class ServiceRuleTest {

    @ServiceId("post") static class PostCtl { public void h() { } }
    @ServiceId("post") static class WrongPrefixCtl { public void h() { } }
    @ServiceId("Bad_Id") static class BadIdCtl { public void h() { } }
    static class NoIdCtl { public void h() { } }
    @ServiceId(ServiceId.FROM_PATH) static class SharedCtl { public void h() { } }

    @Test
    void 주소에서_서비스ID_와_API_여부() {
        assertThat(ServicePaths.serviceId("/actions/post/23/edit")).isEqualTo("post");
        assertThat(ServicePaths.serviceId("/actions/post")).isEqualTo("post");
        assertThat(ServicePaths.serviceId("/login")).isNull();
        assertThat(ServicePaths.isApi("/actions/post/api/posts/1")).isTrue();
        assertThat(ServicePaths.isApi("/actions/post/apis")).isFalse();
        assertThat(ServicePaths.isApi("/actions/post/23")).isFalse();
        assertThat(ServicePaths.isApi("/api/csrf")).isTrue();
        assertThat(ServicePaths.url("post", "/23")).isEqualTo("/actions/post/23");
    }

    @Test
    void 규칙을_지키면_서비스_목록이_만들어진다() throws Exception {
        ServiceRegistry registry = new ServiceRegistry();
        registry.build(handlers(
                "/actions/post", PostCtl.class, "/actions/post/{id}", PostCtl.class,
                "/actions/{serviceId}/api/grids/{gridId}/meta", SharedCtl.class,
                "/login", NoIdCtl.class));
        assertThat(registry.contains("post")).isTrue();
        assertThat(registry.contains("login")).isFalse();
        assertThat(registry.all()).singleElement().satisfies(s -> {
            assertThat(s.patterns()).containsExactly("/actions/post", "/actions/post/{id}");
            assertThat(s.controllers()).containsExactly("PostCtl");
        });
        assertThat(registry.sharedPatterns()).containsExactly("/actions/{serviceId}/api/grids/{gridId}/meta");
    }

    @Test
    void 규칙을_어기면_기동_실패_이유를_모두_알려_준다() {
        ServiceRegistry registry = new ServiceRegistry();
        assertThatThrownBy(() -> registry.build(handlers(
                "/posts", WrongPrefixCtl.class,                 // @ServiceId("post") 인데 /actions/post 아님
                "/actions/bad_id", BadIdCtl.class,              // ID 형식
                "/actions/x", NoIdCtl.class,                    // /actions/ 인데 @ServiceId 없음
                "/actions/post/api/grids", SharedCtl.class)))   // FROM_PATH 인데 {serviceId} 아님
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("WrongPrefixCtl").hasMessageContaining("BadIdCtl")
                .hasMessageContaining("NoIdCtl").hasMessageContaining("SharedCtl");
    }

    @Test
    void 인터셉터는_서비스ID_확인과_권한_판단() throws Exception {
        ServiceRegistry registry = new ServiceRegistry();
        registry.build(handlers("/actions/post", PostCtl.class));
        AtomicReference<ServiceRequest> seen = new AtomicReference<>();
        ServiceInterceptor interceptor = new ServiceInterceptor(registry, r -> {
            seen.set(r);
            return !"guest".equals(r.userId());
        });

        MockHttpServletRequest ok = request("PATCH", "/actions/post/api/posts/1", "hong");
        assertThat(interceptor.preHandle(ok, new MockHttpServletResponse(), null)).isTrue();
        assertThat(ok.getAttribute(RequestContext.SERVICE_ID)).isEqualTo("post");
        assertThat(seen.get()).isEqualTo(new ServiceRequest("hong", "post", "PATCH", "/actions/post/api/posts/1", true));
        assertThat(seen.get().readOnly()).isFalse();

        assertThatThrownBy(() -> interceptor.preHandle(request("GET", "/actions/post", "guest"), new MockHttpServletResponse(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
        assertThatThrownBy(() -> interceptor.preHandle(request("GET", "/actions/nope/1", "hong"), new MockHttpServletResponse(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    private static MockHttpServletRequest request(String method, String uri, String user) {
        MockHttpServletRequest r = new MockHttpServletRequest(method, uri);
        r.getSession(true).setAttribute(RequestContext.LOGIN_USER, user);
        return r;
    }

    private static Map<RequestMappingInfo, HandlerMethod> handlers(Object... pathAndType) throws Exception {
        Map<RequestMappingInfo, HandlerMethod> map = new LinkedHashMap<>();
        for (int i = 0; i < pathAndType.length; i += 2) {
            Class<?> type = (Class<?>) pathAndType[i + 1];
            Object bean = type.getDeclaredConstructor().newInstance();
            map.put(RequestMappingInfo.paths((String) pathAndType[i]).build(), new HandlerMethod(bean, type.getMethod("h")));
        }
        return map;
    }
}
