package com.example.xiper.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 보안 응답 헤더. 모든 응답(화면·JSON·정적·오류)에 붙는다.
 * <ul>
 *   <li>Content-Security-Policy: 스크립트는 이 사이트 파일 + 요청마다 바뀌는 nonce 가 붙은 인라인만 실행.
 *       XSS 로 끼어든 &lt;script&gt;·onclick 은 실행되지 않는다 (출력 escape 다음의 2차 방어).</li>
 *   <li>X-Content-Type-Options: nosniff — JSON 을 HTML 로 추측 실행하지 않게</li>
 *   <li>X-Frame-Options / frame-ancestors: 다른 사이트가 iframe 으로 감싸지 못하게 (클릭재킹)</li>
 *   <li>Referrer-Policy: 다른 사이트로 이동할 때 주소의 경로·검색어를 넘기지 않게</li>
 *   <li>Cache-Control: no-store — 로그아웃 뒤 "뒤로 가기"로 개인 화면이 보이지 않게 (정적 파일 제외)</li>
 * </ul>
 * 템플릿의 인라인 스크립트는 {@code <script th:nonce="${cspNonce}">} 로 쓴다.
 */
public class SecurityHeaderFilter extends OncePerRequestFilter {

    /** 요청 속성 이름. 템플릿에서 ${cspNonce}. */
    public static final String NONCE_ATTRIBUTE = "cspNonce";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String[] STATIC_PREFIXES = {"/css/", "/js/", "/vendor/", "/favicon.ico"};

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String nonce = newNonce();
        request.setAttribute(NONCE_ATTRIBUTE, nonce);

        response.setHeader("Content-Security-Policy", String.join("; ",
                "default-src 'self'",
                "script-src 'self' 'nonce-" + nonce + "'",
                // 그리드·트리가 JS 로 style 을 바꾸고, 템플릿 일부가 style 속성을 쓴다 → 스타일만 인라인 허용
                "style-src 'self' 'unsafe-inline'",
                "img-src 'self' data:",
                "font-src 'self'",
                "connect-src 'self'",
                "object-src 'none'",
                "base-uri 'self'",
                "form-action 'self'",
                "frame-ancestors 'none'"));
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        if (!isStatic(request)) {
            response.setHeader("Cache-Control", "no-store");
        }
        chain.doFilter(request, response);
    }

    private static boolean isStatic(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        for (String prefix : STATIC_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static String newNonce() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
