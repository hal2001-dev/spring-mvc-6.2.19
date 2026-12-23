package com.example.xiper.common.interceptor;

import com.example.xiper.common.RequestContext;
import com.example.xiper.common.error.GlobalExceptionResolver;
import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 기본 컨트롤 인터셉터: 컨트롤러 실행 전에 로그인 여부를 확인한다.
 * <ul>
 *   <li>로그인됨 → 통과</li>
 *   <li>화면 요청 → /login?redirect=원래주소 로 이동 (로그인 후 원래 화면으로 돌아감)</li>
 *   <li>API·AJAX 요청 → 401 LOGIN_REQUIRED JSON (GlobalExceptionResolver 가 응답)</li>
 * </ul>
 * 적용·제외 경로는 WebConfig#addInterceptors 에서 지정한다.
 */
public class ControlInterceptor implements HandlerInterceptor {

    public static final String LOGIN_PATH = "/login";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (loginUser(request) != null) {
            return true;
        }
        if (GlobalExceptionResolver.wantsJson(request, handler)) {
            // preHandle 에서 던진 예외도 HandlerExceptionResolver 가 처리한다
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED,
                    "미로그인 접근: " + request.getMethod() + " " + request.getRequestURI());
        }
        response.sendRedirect(request.getContextPath() + LOGIN_PATH + "?redirect="
                + URLEncoder.encode(returnPath(request), StandardCharsets.UTF_8));
        return false;
    }

    private static String loginUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (String) session.getAttribute(RequestContext.LOGIN_USER);
    }

    /** 로그인 후 돌아갈 주소. GET 은 원래 주소, form 전송(POST 등)은 다시 보낼 수 없으므로 목록으로. */
    private static String returnPath(HttpServletRequest request) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return "/actions/post";
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return request.getQueryString() == null ? path : path + "?" + request.getQueryString();
    }

    /**
     * 로그인 후 이동할 주소 검증 (오픈 리다이렉트 방지): 이 사이트 안의 경로만 허용한다.
     * "//evil.com", "/\evil.com", "http://..." 등은 거부하고 기본 주소를 쓴다.
     */
    public static String safeRedirect(String redirect) {
        if (redirect == null || !redirect.startsWith("/") || redirect.startsWith("//")
                || redirect.contains("\\") || redirect.startsWith(LOGIN_PATH)
                || redirect.chars().anyMatch(Character::isISOControl)) {
            return "/actions/post";
        }
        return redirect;
    }
}
