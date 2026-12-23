package com.example.xiper.common.i18n;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

/**
 * ?lang=en 으로 언어 변경. 지원하지 않는 값(?lang=fr, ?lang=<script>)은 기본 언어로 되돌린다.
 * 선택한 언어는 LocaleResolver(쿠키 "lang")에 저장되어 다음 요청에도 유지된다.
 */
public class SupportedLocaleChangeInterceptor extends LocaleChangeInterceptor {

    public static final List<Locale> SUPPORTED = List.of(Locale.KOREAN, Locale.ENGLISH);

    public SupportedLocaleChangeInterceptor() {
        setParamName("lang");
        setIgnoreInvalidLocale(true);
    }

    /** 업로드 요청은 건너뛴다: 파라미터를 읽는 순간 본문 전체가 로그인·CSRF 검사 전에 해석된다. */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws ServletException {
        String type = request.getContentType();
        if (type != null && type.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            return true;
        }
        return super.preHandle(request, response, handler);
    }

    @Override
    protected Locale parseLocaleValue(String localeValue) {
        Locale requested = super.parseLocaleValue(localeValue);
        if (requested == null) {
            return null;
        }
        return SUPPORTED.stream()
                .filter(l -> l.getLanguage().equals(requested.getLanguage()))
                .findFirst()
                .orElse(null);   // null → 기본 언어
    }
}
