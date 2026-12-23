package com.example.xiper.common.config;

import com.example.xiper.common.file.AttachmentService;
import com.example.xiper.common.security.SecurityHeaderFilter;
import com.example.xiper.common.service.ServicePaths;
import jakarta.servlet.Filter;
import jakarta.servlet.MultipartConfigElement;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRegistration;
import jakarta.servlet.SessionTrackingMode;
import jakarta.servlet.http.HttpServletRequest;
import java.util.EnumSet;
import org.springframework.web.filter.CharacterEncodingFilter;
import org.springframework.web.filter.DelegatingFilterProxy;
import org.springframework.web.filter.HiddenHttpMethodFilter;
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

/**
 * web.xml 대체. 서블릿 컨테이너가 시작될 때 SpringServletContainerInitializer 를 통해 호출된다.
 */
public class WebAppInitializer extends AbstractAnnotationConfigDispatcherServletInitializer {

    @Override
    public void onStartup(ServletContext servletContext) throws ServletException {
        super.onStartup(servletContext);
        // 세션 ID 를 URL(;jsessionid=...)에 붙이지 않고 쿠키로만 관리
        servletContext.setSessionTrackingModes(EnumSet.of(SessionTrackingMode.COOKIE));
        // 세션 쿠키: JS 에서 읽지 못하게(HttpOnly), 다른 사이트에서 시작된 POST 에는 보내지 않게(SameSite=Lax — CSRF 1차 방어)
        // HTTPS 운영이면 setSecure(true) 도 켠다
        servletContext.getSessionCookieConfig().setHttpOnly(true);
        servletContext.getSessionCookieConfig().setAttribute("SameSite", "Lax");
    }

    @Override
    protected Class<?>[] getRootConfigClasses() {
        return new Class<?>[]{RootConfig.class};
    }

    @Override
    protected Class<?>[] getServletConfigClasses() {
        return new Class<?>[]{WebConfig.class};
    }

    @Override
    protected String[] getServletMappings() {
        return new String[]{"/"};
    }

    /** 파일 업로드. 여기 한도는 서버 보호용이고, 화면에 안내하는 한도는 file.max-size-mb (AttachmentService). */
    @Override
    protected void customizeRegistration(ServletRegistration.Dynamic registration) {
        long limit = AttachmentService.REQUEST_LIMIT_MB * 1024L * 1024L;
        registration.setMultipartConfig(new MultipartConfigElement("", limit, limit + 1024 * 1024, 1024 * 1024));
    }

    @Override
    protected Filter[] getServletFilters() {
        CharacterEncodingFilter encodingFilter = new CharacterEncodingFilter("UTF-8", true);
        // <form> 의 _method=put/delete 를 실제 HTTP 메서드로 변환
        // JSON API 는 실제 메서드를 쓰므로 제외 — 여기서 _method 를 읽으면 업로드 본문이 로그인·CSRF 검사 전에 해석되고,
        // 한도 초과가 공통 오류 응답이 아닌 컨테이너 오류 화면으로 나간다
        HiddenHttpMethodFilter methodFilter = new HiddenHttpMethodFilter() {
            @Override
            protected boolean shouldNotFilter(HttpServletRequest request) {
                return ServicePaths.isApi(request.getRequestURI().substring(request.getContextPath().length()));
            }
        };
        // 접속 로그: Root 컨텍스트의 "accessLogFilter" 빈에 위임 (빈이라 DI·설정값 사용 가능)
        // methodFilter 다음에 두어 PUT/DELETE 를 실제 메서드로 기록한다
        DelegatingFilterProxy accessLogFilter = new DelegatingFilterProxy("accessLogFilter");
        // 보안 헤더(CSP nonce 포함)는 맨 앞: 오류 응답·정적 파일까지 모두 붙게
        return new Filter[]{new SecurityHeaderFilter(), encodingFilter, methodFilter, accessLogFilter};
    }
}
