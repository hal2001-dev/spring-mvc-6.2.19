# 요청 처리 흐름

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [code-map.md](code-map.md), [../components/README.md](../components/README.md)

## 요약
요청 하나가 어떤 순서로 공통 컴포넌트를 지나는지. 어디에 무엇을 넣어야 하는지 판단할 때 본다.

```
브라우저/클라이언트
  │
  ▼  Servlet 컨테이너 (Jetty 12 / Tomcat 10.1)
┌──────────────────────── Filter (WebAppInitializer#getServletFilters) ────────────────────────┐
│ 1. CharacterEncodingFilter   UTF-8                                                          │
│ 2. HiddenHttpMethodFilter    _method=put/delete → PUT/DELETE                                │
│ 3. AccessLogFilter           traceId 생성·MDC, 시간 측정 ──────────────┐ (finally) 비동기 저장 │
└───────────────────────────────────────────────────────────────────────┼─────────────────────┘
  ▼  DispatcherServlet (Servlet 컨텍스트: WebConfig)                     │
  ├─ HandlerMapping  → 핸들러 결정 (BEST_MATCHING_PATTERN → 접속 로그)    │
  ├─ Interceptor: ControlInterceptor  로그인 확인                         │
  │     미로그인 화면 → 302 /login   │ API → BusinessException(LOGIN_REQUIRED)
  ├─ Controller  (@Valid 바인딩·검증 → BindingResult)                     │
  │     └─ Service (Root 컨텍스트, @Transactional) → Mapper(MyBatis XML) → PostgreSQL
  ├─ 예외 발생 시 HandlerExceptionResolver 체인                           │
  │     1. ExceptionHandlerExceptionResolver (컨트롤러 @ExceptionHandler)
  │     2. GlobalExceptionResolver  → JSON 또는 error/error.html, ERROR_CODE → 접속 로그
  │     3. ResponseStatus / DefaultHandlerExceptionResolver (보통 도달 안 함)
  └─ View: ThymeleafViewResolver → templates/*.html (fragments/common, fragments/form)
                                                                         │
                                  access_log ◄── AccessLogWriter ◄───────┘

배치 (요청과 별개, Root 컨텍스트)
  ThreadPoolTaskScheduler(batch-1..4) → @Scheduled 메서드 프록시
     → BatchMonitorAspect (@BatchJob) → [Transactional] → 배치 본문
     → BatchExecutionRecorder (REQUIRES_NEW) → batch_execution
```

## 컨텍스트 구성 (ADR-005)

| 컨텍스트 | 설정 | 담는 것 |
|---|---|---|
| Root | `RootConfig` (+ `@Import(BatchConfig)`) | context.properties, DataSource, MyBatis, 트랜잭션, MessageSource, Service·Mapper, 배치·Aspect, 접속 로그 Filter 빈, CodeService, FormMetadata |
| Servlet | `WebConfig` | `@EnableWebMvc`, Controller(`web` 패키지), Thymeleaf, Jackson 컨버터, Interceptor, 예외 리졸버, 정적 리소스 |

Root 스캔은 `@Controller`·`@ControllerAdvice`·`@Configuration` 을 제외한다 — 빠뜨리면 `WebConfig` 가 Root 에도 올라가 MVC·AOP 가 두 번 구성된다 (ISSUE-002).

## 어디에 넣을까

| 하고 싶은 것 | 위치 |
|---|---|
| 모든 요청(정적 리소스·다른 서블릿 포함), 요청/응답 래핑, 보안 헤더 | Filter |
| 로그인·권한, 핸들러 종류에 따른 처리 | Interceptor |
| 업무 규칙 | Service (예외는 BusinessException) |
| 오류 응답 형식 | GlobalExceptionResolver (한곳) |
| 화면 공통 마크업 | `fragments/common.html`, `fragments/form.html` |
