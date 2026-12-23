package com.example.xiper.common.config;

import com.example.xiper.common.error.GlobalExceptionResolver;
import com.example.xiper.common.interceptor.ControlInterceptor;
import com.example.xiper.common.json.HtmlCharacterEscapes;
import com.example.xiper.common.security.CsrfInterceptor;
import com.example.xiper.common.security.CsrfRequestDataValueProcessor;
import org.springframework.web.servlet.support.RequestDataValueProcessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templatemode.TemplateMode;

/**
 * DispatcherServlet ApplicationContext: Controller, ViewResolver, 정적 리소스.
 */
@Configuration
@EnableWebMvc
@ComponentScan(basePackages = "com.example.xiper", useDefaultFilters = false,
        includeFilters = {
                @ComponentScan.Filter(Controller.class),
                @ComponentScan.Filter(ControllerAdvice.class)
        })
public class WebConfig implements WebMvcConfigurer {

    /** JSON 직렬화: 날짜를 "2026-12-22T17:30:00" 형식 문자열로. */
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = Jackson2ObjectMapperBuilder.json()
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
        // < > & ' 를 \u003c 형태로 (값은 그대로, HTML 로 오인·삽입돼도 태그가 되지 않게)
        mapper.getFactory().setCharacterEscapes(new HtmlCharacterEscapes());
        return mapper;
    }

    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        converters.stream()
                .filter(MappingJackson2HttpMessageConverter.class::isInstance)
                .map(MappingJackson2HttpMessageConverter.class::cast)
                .forEach(converter -> converter.setObjectMapper(objectMapper()));
    }

    @Value("${error.include-detail:false}")
    private boolean includeErrorDetail;

    /** 서비스 권한 판단 (Root 빈 — 기본은 LoggedInServiceAuthorizer, 실제 구현으로 교체). */
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.xiper.common.service.ServiceAuthorizer serviceAuthorizer;

    /** 서비스 목록 + URL 규칙 검사 (@ServiceId 컨트롤러에서 모음, 규칙 위반이면 기동 실패). */
    @Bean
    public com.example.xiper.common.service.ServiceRegistry serviceRegistry() {
        return new com.example.xiper.common.service.ServiceRegistry();
    }

    /** Root 의 messageSource (messages*.properties). */
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.context.MessageSource messageSource;

    /**
     * 현재 언어 결정: 쿠키 "lang"(?lang=en 으로 바꾼 값) → 없으면 한국어.
     * 빈 이름이 "localeResolver" 여야 DispatcherServlet 이 쓴다.
     * 브라우저 언어(Accept-Language)를 따르게 하려면 setDefaultLocale 을 지우면 된다.
     */
    @Bean
    public org.springframework.web.servlet.LocaleResolver localeResolver() {
        org.springframework.web.servlet.i18n.CookieLocaleResolver resolver =
                new org.springframework.web.servlet.i18n.CookieLocaleResolver("lang");
        resolver.setDefaultLocale(java.util.Locale.KOREAN);
        resolver.setCookieMaxAge(java.time.Duration.ofDays(365));
        return resolver;
    }

    /**
     * MVC 검증(@Valid)도 messages*.properties 로: 어노테이션 message="{valid.post.title.required}" 를 요청 언어로.
     */
    @Override
    public org.springframework.validation.Validator getValidator() {
        org.springframework.validation.beanvalidation.LocalValidatorFactoryBean validator =
                new org.springframework.validation.beanvalidation.LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource);
        return validator;
    }

    /**
     * 기본 순서: [ExceptionHandlerExceptionResolver, ResponseStatusExceptionResolver, DefaultHandlerExceptionResolver]
     * 1번 자리에 넣어 컨트롤러의 @ExceptionHandler 다음, Spring 기본 처리(sendError) 이전에 동작하게 한다.
     */
    @Override
    public void extendHandlerExceptionResolvers(List<HandlerExceptionResolver> resolvers) {
        resolvers.add(Math.min(1, resolvers.size()), new GlobalExceptionResolver(objectMapper(), includeErrorDetail, messageSource));
    }

    /**
     * 기본 컨트롤 인터셉터: 로그인하지 않은 사용자는 로그인 화면으로.
     * 로그인 화면·정적 리소스는 제외한다 (제외하지 않으면 로그인 화면으로 무한 리다이렉트).
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 언어 변경(?lang=en)은 가장 먼저 — 이후의 오류 응답도 바뀐 언어로
        registry.addInterceptor(new com.example.xiper.common.i18n.SupportedLocaleChangeInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns("/css/**", "/js/**", "/vendor/**", "/favicon.ico");
        // CSRF 먼저: 로그인 요청도 검사, 정적 파일은 세션을 만들지 않게 제외
        registry.addInterceptor(new CsrfInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns("/css/**", "/js/**", "/vendor/**", "/favicon.ico");
        registry.addInterceptor(new ControlInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns(ControlInterceptor.LOGIN_PATH, "/css/**", "/js/**", "/vendor/**", "/favicon.ico");
        // 서비스: /actions/{서비스ID}/** — 서비스 ID 확인(없으면 404) + 권한(ServiceAuthorizer, 없으면 403)
        registry.addInterceptor(new com.example.xiper.common.service.ServiceInterceptor(serviceRegistry(), serviceAuthorizer))
                .addPathPatterns("/actions/**");
        // 업무 전용 인터셉터는 여기 적지 않는다 — 그 업무의 WebMvcConfigurer 가 order(1 이상)로 등록 (예: SystemWebConfigurer)
    }

    /** multipart 요청 해석. 빈 이름 고정 ("multipartResolver"). 한도는 WebAppInitializer. */
    @Bean
    public org.springframework.web.multipart.MultipartResolver multipartResolver() {
        var resolver = new org.springframework.web.multipart.support.StandardServletMultipartResolver();
        resolver.setResolveLazily(true);   // 로그인·CSRF 검사를 통과한 뒤에 본문을 해석
        return resolver;
    }

    /** th:action form 에 hidden _csrf 자동 추가. 빈 이름 고정 ("requestDataValueProcessor"). */
    @Bean
    public RequestDataValueProcessor requestDataValueProcessor() {
        return new CsrfRequestDataValueProcessor();
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/actions/post");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/css/**").addResourceLocations("classpath:/static/css/");
        registry.addResourceHandler("/js/**").addResourceLocations("classpath:/static/js/");
        // 외부 라이브러리는 버전 폴더로 두므로 길게 캐시해도 된다 (버전을 올리면 경로가 바뀜)
        registry.addResourceHandler("/vendor/**").addResourceLocations("classpath:/static/vendor/")
                .setCacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(30)));
    }

    @Bean
    public SpringResourceTemplateResolver templateResolver(ApplicationContext applicationContext) {
        SpringResourceTemplateResolver resolver = new SpringResourceTemplateResolver();
        resolver.setApplicationContext(applicationContext);
        resolver.setPrefix("classpath:/templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false); // 개발 편의. 운영에서는 true
        return resolver;
    }

    @Bean
    public SpringTemplateEngine templateEngine(SpringResourceTemplateResolver templateResolver) {
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templateResolver);
        engine.setEnableSpringELCompiler(true);
        return engine;
    }

    /** ViewResolver 빈은 DispatcherServlet 이 자동으로 찾아 쓴다. */
    @Bean
    public ThymeleafViewResolver thymeleafViewResolver(SpringTemplateEngine templateEngine) {
        ThymeleafViewResolver resolver = new ThymeleafViewResolver();
        resolver.setTemplateEngine(templateEngine);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setOrder(1);
        return resolver;
    }
}
