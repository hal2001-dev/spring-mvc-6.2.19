# 기술 스택

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [decisions.md](decisions.md), [code-map.md](code-map.md), [../related-projects.md](../related-projects.md)

## 요약
Spring Boot 없이 Spring Framework 6.2.19 를 Java Config 로 직접 구성. 버전은 `pom.xml` 의 properties 가 기준.

| 구분 | 선택 | 버전 | 이유 |
|---|---|---|---|
| Java | 17 (`maven.compiler.release=17`) | 로컬 빌드는 JDK 25 | 요구사항. 로컬에 JDK 17 미설치 → release 17 로 바이트코드 고정 |
| Web | Spring MVC (`spring-webmvc`) | 6.2.19 (BOM) | 요구사항 |
| Servlet | Jakarta Servlet 6.0 (provided) | 6.0.0 | Tomcat 10.1+ / Jetty 12 ee10 |
| View | Thymeleaf (`thymeleaf-spring6`) | 3.1.8 | JSP 대비 자동 escape, 조각(fragment) 재사용 |
| DB 접근 | MyBatis + mybatis-spring | 3.5.19 / 3.0.6 | Mapper XML + `@Mapper` 인터페이스, record 생성자 자동 매핑 (ADR-018) |
| 커넥션 풀 | HikariCP | 6.3.3 | Java 11+ 라인 |
| DB | PostgreSQL | 16 (Docker) | 요구사항 |
| JDBC | postgresql | 42.7.15 | |
| 테스트 | ArchUnit | 1.5.1 | 패키지 참조 규칙 검사 (ADR-023) |
| DB (옵션) | Oracle 12c + ojdbc11 | 21.21.0.0 | Maven 프로필 `oracle`. 12c 를 지원하는 21c 드라이버 계열 (ADR-022) |
| 검증 | Hibernate Validator + Expressly(EL) | 8.0.6 / 5.0.0 | Jakarta Validation 3.0 |
| JSON | Jackson databind + jsr310 | 2.20.2 (BOM) | REST API, 오류 JSON |
| AOP | AspectJ weaver (Spring AOP 프록시) | 1.9.27 | `@Aspect` 배치 모니터링 |
| 로깅 | Logback | 1.5.38 | SLF4J, MDC(traceId) |
| 실행 | Jetty Maven Plugin (ee10) | 12.0.42 | `mvn jetty:run`. 배포는 WAR |
| 테스트 | JUnit 5 / Mockito / AssertJ / Hamcrest / json-path | 5.14.5 / 5.25.0 / 3.27.7 / 3.0 / 2.9.0 | MockMvc standalone |

## 버전 선택 메모
- Spring 6.2 라인에 맞춰 Jakarta EE 10 계열(Hibernate Validator 8, Servlet 6.0)을 썼다. Validator 9·JUnit 6·Jackson 3 은 Spring 7 계열.
- json-path 3.0 대신 2.9.0 (Spring 6.2 가 검증한 라인).

## 출처
- `pom.xml`, `raw/requirements/2026-12-22-user-requests.md` #2
