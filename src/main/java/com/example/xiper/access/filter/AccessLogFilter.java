package com.example.xiper.access.filter;

import com.example.xiper.access.domain.AccessLog;
import com.example.xiper.access.service.AccessLogWriter;
import com.example.xiper.common.RequestContext;
import com.example.xiper.common.ServerInfo;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

/**
 * 모든 요청의 접속 정보를 기록한다:
 * 시작·종료 시간, 수행 시간, 서버(이름/IP/포트), 사용자 IP, 사용자 ID, 세션, URL, 상태 코드, 오류 코드.
 *
 * <p>Root 컨텍스트 빈이며 WebAppInitializer 의 DelegatingFilterProxy("accessLogFilter") 로 연결된다.
 * DB 저장은 {@link AccessLogWriter} 가 비동기로 하므로 응답 시간에 영향을 주지 않는다.
 */
@Component("accessLogFilter")
public class AccessLogFilter extends OncePerRequestFilter {

    private final AccessLogWriter writer;
    private final ServerInfo server;
    private final List<String> excludePaths;
    private final boolean trustForwardedFor;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public AccessLogFilter(AccessLogWriter writer, ServerInfo server,
                           @Value("${access-log.exclude-paths:}") String excludePaths,
                           @Value("${access-log.trust-forwarded-for:false}") boolean trustForwardedFor) {
        this.writer = writer;
        this.server = server;
        this.excludePaths = Arrays.stream(excludePaths.split(","))
                .map(String::trim).filter(StringUtils::hasText).toList();
        this.trustForwardedFor = trustForwardedFor;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return excludePaths.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String traceId = RequestContext.newTraceId();
        request.setAttribute(RequestContext.TRACE_ID, traceId);
        MDC.put(RequestContext.TRACE_ID, traceId);

        // 로그아웃처럼 처리 중 세션이 없어지는 경우를 위해 시작 시점 사용자도 기억
        String userBefore = loginUser(request.getSession(false));
        LocalDateTime startTime = LocalDateTime.now();
        long startNanos = System.nanoTime();
        int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR; // 처리 중 예외가 밖으로 나오면 500
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            HttpSession session = request.getSession(false);
            String user = loginUser(session);

            writer.write(new AccessLog(
                    null,
                    traceId,
                    session != null ? session.getId() : request.getRequestedSessionId(),
                    user != null ? user : userBefore,
                    clientIp(request),
                    truncate(request.getHeader("User-Agent"), 300),
                    server.name(),
                    request.getLocalAddr(),
                    request.getLocalPort(),
                    request.getMethod(),
                    truncate(request.getRequestURI(), 500),
                    truncate(request.getQueryString(), 1000),
                    (String) request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE),
                    (String) request.getAttribute(RequestContext.SERVICE_ID),
                    status,
                    durationMs,
                    startTime,
                    LocalDateTime.now(),
                    (String) request.getAttribute(RequestContext.ERROR_CODE)));
            MDC.remove(RequestContext.TRACE_ID);
            MDC.remove("serviceId");   // ServiceInterceptor 가 넣은 값 (권한 오류로 afterCompletion 이 안 불린 경우 대비)
        }
    }

    /** 사용자 IP. 프록시 뒤라면 access-log.trust-forwarded-for=true 로 X-Forwarded-For 의 첫 값을 쓴다. */
    String clientIp(HttpServletRequest request) {
        if (trustForwardedFor) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (StringUtils.hasText(forwarded)) {
                return truncate(forwarded.split(",")[0].trim(), 45);
            }
        }
        return request.getRemoteAddr();
    }

    private static String loginUser(HttpSession session) {
        if (session == null) {
            return null;
        }
        try {
            return (String) session.getAttribute(RequestContext.LOGIN_USER);
        } catch (IllegalStateException invalidated) {
            return null;
        }
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
