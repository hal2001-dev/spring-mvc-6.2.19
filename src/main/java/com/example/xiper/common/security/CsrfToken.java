package com.example.xiper.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 세션별 CSRF 토큰 (synchronizer token).
 * 다른 사이트는 이 값을 읽을 수 없으므로, 값이 맞는 요청은 이 사이트 화면에서 보낸 것이다.
 */
public final class CsrfToken {

    public static final String SESSION_ATTRIBUTE = CsrfToken.class.getName();
    /** 요청 속성 이름. 템플릿에서 ${csrfToken}. */
    public static final String REQUEST_ATTRIBUTE = "csrfToken";
    public static final String HEADER = "X-CSRF-TOKEN";
    public static final String PARAMETER = "_csrf";

    private static final SecureRandom RANDOM = new SecureRandom();

    private CsrfToken() {
    }

    /** 세션 토큰. 없으면 만든다 (세션도 필요하면 만든다). */
    public static String get(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        synchronized (session) {
            String token = (String) session.getAttribute(SESSION_ATTRIBUTE);
            if (token == null) {
                byte[] bytes = new byte[32];
                RANDOM.nextBytes(bytes);
                token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
                session.setAttribute(SESSION_ATTRIBUTE, token);
            }
            return token;
        }
    }

    /** 요청의 헤더 또는 파라미터 토큰이 세션 토큰과 같은가. 비교 시간이 값에 따라 달라지지 않게 비교한다. */
    public static boolean matches(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String expected = session == null ? null : (String) session.getAttribute(SESSION_ATTRIBUTE);
        String actual = request.getHeader(HEADER);
        if (actual == null) {
            actual = request.getParameter(PARAMETER);
        }
        return expected != null && actual != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }
}
