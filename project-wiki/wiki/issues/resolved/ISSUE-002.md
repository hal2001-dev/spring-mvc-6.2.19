# ISSUE-002: Root 컨텍스트가 WebConfig 까지 스캔

**상태**: resolved · **등록/해결**: 2026-12-22

## 증상
겉으로는 정상 동작. AOP 추가 중 코드 리뷰로 발견: `@EnableWebMvc` 와 컨트롤러 스캔이 Root·Servlet 두 컨텍스트에 모두 구성됨.
## 원인 분석
`RootConfig` 의 `@ComponentScan("com.example.board")` 가 `@Controller` 만 제외 → 같은 패키지 트리의 `@Configuration WebConfig` 도 등록.
## 해결 방법
Root 스캔 제외에 `ControllerAdvice`, `Configuration` 추가, `BatchConfig` 는 `@Import`.
## 재발 방지
새 `@Configuration` 은 Root 면 `RootConfig` 에 `@Import`, Servlet 이면 `WebAppInitializer#getServletConfigClasses`. ADR-005.
