package com.example.xiper.system.controller;

import com.example.xiper.system.service.AdminAccess;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 시스템 정보 화면 전용 웹 설정. 공통 WebConfig 가 업무를 참조하지 않도록 인터셉터를 업무 쪽에서 등록한다.
 * Root 컨텍스트의 빈이지만 @EnableWebMvc 가 상위 컨텍스트의 WebMvcConfigurer 까지 모아서 적용한다.
 */
@Component
public class SystemWebConfigurer implements WebMvcConfigurer {

    /** 공통 인터셉터(order 0: 언어·CSRF·로그인·서비스) 뒤에 실행. */
    private static final int AFTER_COMMON = 1;

    private final AdminAccess access;

    public SystemWebConfigurer(AdminAccess access) {
        this.access = access;
    }

    /** 서비스 권한과 별도로 관리자만 (실제 권한을 ServiceAuthorizer 로 구현하면 합쳐도 된다). */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AdminInterceptor(access))
                .addPathPatterns("/actions/system-info", "/actions/system-info/**")
                .order(AFTER_COMMON);
    }
}
