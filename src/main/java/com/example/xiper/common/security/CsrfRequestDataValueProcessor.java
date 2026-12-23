package com.example.xiper.common.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.servlet.support.RequestDataValueProcessor;

/**
 * Thymeleaf(th:action) 가 form 을 그릴 때 hidden 필드를 덧붙이는 Spring 확장점.
 * 빈 이름이 반드시 "requestDataValueProcessor" 여야 한다 (WebConfig).
 * GET form(검색)에는 넣지 않는다 — 토큰이 주소창·로그·Referer 로 새지 않게.
 */
public class CsrfRequestDataValueProcessor implements RequestDataValueProcessor {

    private static final String METHOD_ATTRIBUTE = CsrfRequestDataValueProcessor.class.getName() + ".GET";

    @Override
    public String processAction(HttpServletRequest request, String action, String httpMethod) {
        request.setAttribute(METHOD_ATTRIBUTE, "get".equalsIgnoreCase(httpMethod));
        return action;
    }

    @Override
    public String processFormFieldValue(HttpServletRequest request, String name, String value, String type) {
        return value;
    }

    @Override
    public Map<String, String> getExtraHiddenFields(HttpServletRequest request) {
        if (Boolean.TRUE.equals(request.getAttribute(METHOD_ATTRIBUTE))) {
            return Map.of();
        }
        return Map.of(CsrfToken.PARAMETER, CsrfToken.get(request));
    }

    @Override
    public String processUrl(HttpServletRequest request, String url) {
        return url;
    }
}
