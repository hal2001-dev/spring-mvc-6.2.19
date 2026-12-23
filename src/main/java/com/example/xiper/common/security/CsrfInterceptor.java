package com.example.xiper.common.security;

import com.example.xiper.common.exception.BusinessException;
import com.example.xiper.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * CSRF 검사. 상태를 바꾸는 요청(POST·PUT·PATCH·DELETE)은 세션 토큰이 있어야 한다.
 * <ul>
 *   <li>화면 form: th:action 이 있는 form 에 hidden _csrf 가 자동으로 들어간다 ({@link CsrfRequestDataValueProcessor})</li>
 *   <li>JS: XiperUI.ajax·그리드가 &lt;meta name="csrf-token"&gt; 값을 X-CSRF-TOKEN 헤더로 보낸다</li>
 *   <li>API 클라이언트: GET /api/csrf 로 토큰을 받아 헤더로</li>
 * </ul>
 * Filter 가 아니라 Interceptor 로 둔 이유: 실패를 BusinessException 으로 던지면 GlobalExceptionResolver 가
 * 화면/JSON 을 알아서 고르고 추적 ID·접속 로그 오류 코드까지 같은 방식으로 남는다.
 * 로그인 체크(ControlInterceptor)보다 앞에 등록한다 — 로그인 요청 자체도 검사 대상 (로그인 CSRF 방지).
 */
public class CsrfInterceptor implements HandlerInterceptor {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!SAFE_METHODS.contains(request.getMethod()) && !CsrfToken.matches(request)) {
            throw new BusinessException(ErrorCode.CSRF_INVALID,
                    "CSRF 토큰 불일치: " + request.getMethod() + " " + request.getRequestURI());
        }
        // 화면(meta 태그)·form 에서 쓰도록 요청 속성에 둔다
        request.setAttribute(CsrfToken.REQUEST_ATTRIBUTE, CsrfToken.get(request));
        return true;
    }
}
