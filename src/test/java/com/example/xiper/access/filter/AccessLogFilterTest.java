package com.example.xiper.access.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.xiper.access.domain.AccessLog;
import com.example.xiper.access.service.AccessLogWriter;
import com.example.xiper.common.RequestContext;
import com.example.xiper.common.ServerInfo;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AccessLogFilterTest {

    AccessLogWriter writer;
    AccessLogFilter filter;

    @BeforeEach
    void setUp() {
        writer = mock(AccessLogWriter.class);
        filter = new AccessLogFilter(writer, new ServerInfo(new StandardEnvironment()), "/css/**", false);
    }

    private AccessLog captured() {
        ArgumentCaptor<AccessLog> captor = ArgumentCaptor.forClass(AccessLog.class);
        verify(writer).write(captor.capture());
        return captor.getValue();
    }

    @Test
    void 요청_정보를_기록한다() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actions/post");
        request.setQueryString("page=2");
        request.setRemoteAddr("10.0.0.7");
        request.addHeader("User-Agent", "JUnit");
        request.getSession(true).setAttribute(RequestContext.LOGIN_USER, "hong");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        AccessLog log = captured();
        assertThat(log.userId()).isEqualTo("hong");
        assertThat(log.clientIp()).isEqualTo("10.0.0.7");
        assertThat(log.method()).isEqualTo("GET");
        assertThat(log.uri()).isEqualTo("/actions/post");
        assertThat(log.queryString()).isEqualTo("page=2");
        assertThat(log.userAgent()).isEqualTo("JUnit");
        assertThat(log.status()).isEqualTo(200);
        assertThat(log.sessionId()).isEqualTo(request.getSession().getId());
        assertThat(log.serverName()).isNotBlank();
        assertThat(log.endTime()).isAfterOrEqualTo(log.startTime());
        assertThat(log.traceId()).isEqualTo(request.getAttribute(RequestContext.TRACE_ID));
    }

    @Test
    void 로그아웃으로_세션이_없어져도_사용자_ID_유지() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");
        request.getSession(true).setAttribute(RequestContext.LOGIN_USER, "hong");

        filter.doFilter(request, new MockHttpServletResponse(),
                (req, res) -> ((MockHttpServletRequest) req).getSession().invalidate());

        assertThat(captured().userId()).isEqualTo("hong");
    }

    @Test
    void 처리중_예외가_밖으로_나오면_500_으로_기록() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/boom");

        assertThatThrownBy(() -> filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(captured().status()).isEqualTo(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }

    @Test
    void 제외_경로는_기록하지_않는다() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/css/style.css"), new MockHttpServletResponse(),
                new MockFilterChain());
        verify(writer, never()).write(any());
    }

    @Test
    void X_Forwarded_For_는_설정했을_때만_사용() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actions/post");
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.5, 10.0.0.1");

        assertThat(filter.clientIp(request)).isEqualTo("10.0.0.1");
        AccessLogFilter trusting = new AccessLogFilter(writer, new ServerInfo(new StandardEnvironment()), "", true);
        assertThat(trusting.clientIp(request)).isEqualTo("203.0.113.5");
    }
}
