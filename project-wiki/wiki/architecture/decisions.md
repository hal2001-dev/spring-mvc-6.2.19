# Architecture Decision Records

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [stack.md](stack.md), [request-flow.md](request-flow.md), [../components/README.md](../components/README.md)

---

## ADR-001: Spring Boot 없이 순수 Spring MVC + Java Config + WAR
**날짜**: 2026-12-22 · **상태**: accepted
### 배경
"스프링 mvc 6.2.19 로 샘플" 요청. 기존 SI 프로젝트(eGovFrame 등)는 WAR + 외부 WAS 구조.
### 선택지
1. Spring Boot 3.x (Spring 6.2 포함) / 2. 순수 Spring MVC + web.xml / 3. 순수 Spring MVC + Java Config(`WebApplicationInitializer`)
### 결정
3. `AbstractAnnotationConfigDispatcherServletInitializer`, WAR 패키징, 개발 실행은 `mvn jetty:run`.
### 결과
Boot 자동 설정이 하는 일(DataSource, Jackson, MessageSource, 스케줄러 …)을 `RootConfig`/`WebConfig`/`BatchConfig` 에 직접 적는다 — 구성이 코드에 모두 드러남. Tomcat 10.1+ 에 그대로 배포 가능.

## ADR-002: DB 접근은 JdbcClient (MyBatis·JPA 미사용)
**날짜**: 2026-12-22 · **상태**: superseded → ADR-018 (MyBatis)
### 배경
게시판 수준 CRUD. Spring 만으로 끝내고 싶다.
### 결정
Spring 6.1 의 `JdbcClient`. record 매핑(snake_case → camelCase 자동), named parameter, `KeyHolder`.
### 결과
SQL 이 저장소 클래스에 그대로 보인다. MyBatis 로 바꿀 경우 Repository 만 교체하면 Service 위는 그대로.

## ADR-003: 화면은 Thymeleaf
**날짜**: 2026-12-22 · **상태**: accepted
### 결정
JSP 대신 Thymeleaf 3.1. `th:text` 기본 escape, 조각으로 공통 마크업(헤더·폼 컴포넌트) 재사용.
### 결과
XSS 방어가 출력 단계에서 기본 적용 (ADR-010). Thymeleaf 3.1 의 제한식 규칙을 따라야 한다 (ISSUE-005).

## ADR-004: 포트 8007(API 대역) / PG 5439, 127.0.0.1 바인딩
**날짜**: 2026-12-22 · **상태**: accepted
### 배경
상위 `PORTS.md` 규칙. 서버 렌더링이라 화면과 API 가 같은 포트.
### 결정
monitoring(8003)·springboot admin-server(8005) 선례처럼 API 대역 다음 번호 8007. Web 대역 미사용.
고정 DB 계정·데모 로그인이라 LAN 에 열지 않는다.
### 결과
`PORTS.md` 에 행 추가. 다음 프로젝트 예시를 api 8008 / pg 5440 으로 갱신.

## ADR-005: Root / Servlet 컨텍스트 분리, Root 스캔에서 @Configuration 제외
**날짜**: 2026-12-22 · **상태**: accepted
### 배경
eGovFrame 의 context-*.xml / dispatcher-servlet.xml 계층과 같은 분리. 초기 구현에서 Root 스캔이 `WebConfig` 까지 읽음 (ISSUE-002).
### 결정
Root: Service·Mapper·배치·Filter 빈. Servlet: Controller·MVC 설정. Root 스캔 제외 = Controller, ControllerAdvice, Configuration. `BatchConfig` 는 `@Import`.
### 결과
`@EnableWebMvc`·AOP 가 한 번만 구성된다. Servlet 컨텍스트는 Root 빈(@codes 등)을 볼 수 있지만 반대는 불가.

## ADR-006: 예외 처리는 HandlerExceptionResolver 한 개 (ControllerAdvice 대체)
**날짜**: 2026-12-22 · **상태**: accepted (사용자 요청 "exception resolve 추가")
### 선택지
1. `@ControllerAdvice` + `@ExceptionHandler` / 2. `HandlerExceptionResolver` 구현
### 결정
2. `GlobalExceptionResolver` 를 `ExceptionHandlerExceptionResolver` 다음(1번 자리)에 등록. JSON/화면을 요청 종류로 판별.
### 결과
Spring 표준 예외(405·415·타입 오류 …)까지 기본 `sendError` 대신 같은 형식. 컨트롤러 로컬 `@ExceptionHandler` 는 여전히 우선.

## ADR-007: 배치 모니터링은 @Aspect + REQUIRES_NEW 기록
**날짜**: 2026-12-22 · **상태**: accepted (사용자 요청 "배치 aspect")
### 결정
`@BatchJob` 어노테이션 포인트컷, 최우선 순서. 시작 시 RUNNING insert → 종료 시 update. 기록은 REQUIRES_NEW, 기록 실패는 무시.
기동 시 이 서버의 RUNNING → ABORTED.
### 결과
배치 롤백과 무관하게 실패 기록이 남고, 실행 중 배치가 화면에 보인다. 프록시 기반이라 self-invocation 은 기록 안 됨.
### 비고
어노테이션 파라미터 바인딩(`@annotation(batchJob)`)은 테스트 프록시에서 JoinPointMatch 오류 → 메서드에서 직접 읽도록 변경.

## ADR-008: 로그인 체크는 Interceptor (Filter 아님)
**날짜**: 2026-12-22 · **상태**: accepted
### 배경
"기본 Control Interceptor 를 추가해서 로그인 되지 않은 사용자는 로그인 화면으로"
### 결정
`ControlInterceptor` preHandle. 화면 302(원래 주소 유지), API 는 예외 → 리졸버가 401 JSON.
### 결과
핸들러 종류(`@RestController`)를 알아야 JSON/화면을 가를 수 있어 Filter 로는 불가. 정적 리소스도 Spring 이 서빙하므로 누락 범위 없음.

## ADR-009: 접속 로그는 Filter + 비동기 저장, traceId 공용
**날짜**: 2026-12-22 · **상태**: accepted
### 결정
`OncePerRequestFilter` 빈을 `DelegatingFilterProxy` 로 등록(설정값·DI 사용). 저장은 전용 스레드 2개 + 큐 1만, 초과 시 버림.
traceId 를 이 필터가 만들고 MDC·오류 응답·접속 로그가 공유.
### 결과
응답 지연 없이 전 요청 기록. 큐 초과 시 일부 유실 가능(건수는 화면 표시). 세션 "종료 시간"은 마지막 요청 기준.

## ADR-010: XSS 는 출력 escape 로 막고, 입력 escape Filter 는 두지 않는다
**날짜**: 2026-12-22 · **상태**: accepted (사용자 승인 "응")
### 배경
기존 프로젝트에 HTMLInput Filter·Xss Filter(요청 파라미터의 `< > " ' &` 치환)가 있었다.
### 선택지
1. 기존과 같은 입력 escape Filter / 2. 출력 escape 유지 + 보안 헤더(CSP·nosniff) Filter + 필요 필드만 sanitizer / 3. 위험 패턴 제거·거부 Filter (점검 대응)
### 검토
1 은 Thymeleaf 와 이중 escape(화면에 `&lt;` 노출), `@RequestBody` JSON 미적용으로 저장 데이터가 섞임, 검색·글자 수 어긋남.
실측: 출력 escape 만으로 화면 XSS 차단 확인 (`raw/research/2026-12-22-verification.md`). JSON 응답에는 nosniff 헤더 누락.
### 결정
2. 보안 점검에서 "XSS 필터 존재"가 필수면 3 을 추가한다. 구현: ADR-015, [components/security.md](../components/security.md).

## ADR-011: 공통 폼 컴포넌트는 Thymeleaf 조각 + 검증 어노테이션 메타데이터
**날짜**: 2026-12-22 · **상태**: accepted
### 선택지
1. Thymeleaf 조각 / 2. 커스텀 Dialect(`<f:input>` 태그) / 3. 화면마다 직접 작성
### 결정
1. 이름으로 파라미터를 넘기는 조각(선택 파라미터 가능). required·maxlength·min/max 는 `FormMetadata` 가 Bean Validation 메타데이터에서 읽음.
선택지는 `codeGroup` 으로 공통코드 연결.
### 결과
검증 규칙 한곳(폼 클래스). Dialect 보다 단순하고 디버깅 쉬움. 조각 이름·제한식 규칙 준수 필요 (ISSUE-004·005).

## ADR-012: 기본 설정 파일은 context.properties
**날짜**: 2026-12-22 · **상태**: accepted (사용자 확인 "응" — `.properties` 유지)
### 결정
`src/main/resources/context.properties` (`@PropertySource`, UTF-8). 시스템 속성·환경 변수가 우선.
### 결과
`application.properties` 에서 이름 변경. 확장자 `.property` 를 원하면 파일명과 `RootConfig` 한 줄만 바꾸면 된다.

## ADR-013: 그리드는 Tabulator + 서버 XML 컬럼 정의, 정렬·페이징은 서버
**날짜**: 2026-12-22 · **상태**: accepted
### 배경
정렬·페이징 가능한 그리드, 컬럼(타이틀·정렬 가능·출력 필드·출력 변환 Class·넓이·수정 가능)을 서버 XML 로 관리하고 서버에서 내려 달라는 요구.
정렬은 서버에서 실행 가능해야 함.
### 결정
- 라이브러리 **Tabulator 6.7.1** (MIT, 무의존, remote 페이징·정렬·편집·검증 무료). 정적 파일로 포함(CDN 미사용).
- 정의는 `grids/{id}.xml` + `grid.xsd` 검증. 화면에는 메타 JSON 만 (sortColumn·formatter 는 숨김).
- `sortMode` 기본 `server`: 정렬 필드는 XML 화이트리스트 → XML 의 컬럼명만 ORDER BY. `client` 도 선택 가능.
- 출력 변환은 서버 `GridFormatter` (Spring 생성, 주입 가능). editable 컬럼엔 금지.
- 공통 API 하나(`/actions/{서비스ID}/api/grids/{id}`) + 그리드별 `GridDataProvider` 빈.
### 대안
AG Grid Community(서버 row model 은 Enterprise), Toast UI Grid(릴리스 뜸함), Grid.js(편집 없음) — [grid.md](../components/grid.md#라이브러리-비교-선정-tabulator).
### 결과
새 그리드 = XML + 제공자. 잘못된 정의는 기동 실패. OFFSET 페이징이라 대용량은 keyset 검토 필요 (roadmap).

## ADR-014: UI 컴포넌트(toast·메시지·팝업·로딩·진행률·트리)는 자체 경량 스크립트
**날짜**: 2026-12-22 · **상태**: accepted
### 결정
`board-ui.js` 하나(무의존, ~700줄). 메시지·팝업은 표준 `<dialog>`(포커스·Esc·접근성 내장). 문자열은 textContent,
팝업 HTML 은 같은 사이트 서버 조각만. 동작은 data 속성(`data-popup-value`, `data-popup-reload`)으로 → 조각에 스크립트 불필요.
### 대안
jQuery UI / Bootstrap(모달·toast) + jsTree: 기능은 많지만 jQuery·CSS 프레임워크 도입, 이 프로젝트 스타일과 충돌.
SweetAlert2 등 개별 라이브러리 조합: 파일·API 가 제각각.
### 결과
의존성 0, 오류 응답(ErrorResponse) 형식과 통합(추적 ID 표시). 드래그 정렬·가상 스크롤 트리 같은 고급 기능은 없음 → 필요 시 재검토.

## ADR-015: CSRF·보안 헤더는 Spring Security 없이 Filter·Interceptor 로
**날짜**: 2026-12-22 · **상태**: accepted
### 선택지
1. Spring Security 도입 / 2. 필요한 것만 직접 (헤더 Filter + CSRF Interceptor + RequestDataValueProcessor)
### 결정
2. 인증이 데모 수준이고 로그인 체크가 이미 Interceptor(ADR-008)라 Security 의 필터 체인 전체가 과하다.
CSRF 는 세션 동기화 토큰(상수 시간 비교), form 은 `RequestDataValueProcessor` 로 자동 hidden, AJAX 는 meta → 헤더.
CSP 는 요청마다 nonce, `script-src 'self' 'nonce-…'` — 인라인 이벤트 핸들러는 금지 (화면 스크립트 ADR-017 로 대체).
### 결과
ISSUE-006 해결. 실제 인증(사용자 테이블·권한)이 들어오면 Spring Security 로 옮기는 것을 다시 검토 (roadmap).
`style-src 'unsafe-inline'` 은 그리드·트리 때문에 허용.

## ADR-016: 다국어는 MessageSource + 쿠키 언어, JS 는 js.* 만 내려보냄
**날짜**: 2026-12-22 · **상태**: accepted
### 결정
`ResourceBundleMessageSource("messages")`, UTF-8, 시스템 언어로 대체하지 않음(→ 키 없으면 기본 파일=한국어).
`CookieLocaleResolver("lang")` + 지원 언어만 받는 `SupportedLocaleChangeInterceptor`. 검증은 `LocalValidatorFactoryBean` 에 MessageSource 연결.
오류는 `error.{ErrorCode}` 키, 없으면 enum 한국어 (키 누락이 화면 깨짐이 되지 않게). JS 문구는 `js.*` 만 head 인라인(nonce)으로.
### 결과
문구 두 파일 동시 관리 필요. 관리자·견본 화면은 아직 한국어 고정 (roadmap).

## ADR-017: 화면 JS 는 BoardPage 틀 — 정의·생성·이벤트·액션 한 파일
**날짜**: 2026-12-22 · **상태**: accepted
### 배경
화면 JS 가 템플릿 인라인 `<script>` 에 흩어져 구조가 화면마다 다르고, CSP(ADR-015) 에서 인라인은 nonce 의존.
### 선택지
1. 자체 경량 틀 BoardPage / 2. Stimulus (HTML data-action 연결) / 3. Alpine.js (HTML 에 로직, CSP 빌드 필요) / 4. Vue·React (빌드 도구, Thymeleaf 와 이중화)
### 결정
1. "이벤트·액션을 스크립트 하나에서 관리" 요구와 가장 맞고 BoardUI·그리드·CSRF·다국어와 바로 연결, 무의존.
`events` 표 하나에 DOM 이벤트(`click #id`)·컴포넌트 이벤트(`select @이름`)·정의 간 이벤트(`정의:이벤트`).
컴포넌트는 `data-component` 선언형 + `BoardPage.component()` 사용자 정의. 영역(`data-page`)은 여러 개·중첩, 안쪽 영역은 제외해 이벤트가 섞이지 않음.
비동기 액션은 버튼 잠금·오류 창을 틀이 공통 처리.
### 결과
템플릿 인라인 스크립트 0 (공통 head 다국어 하나 제외). 견본 4개 화면 전환. 복잡한 화면은 Vue 부분 도입 여지 남김.

## ADR-018: DB 접근을 MyBatis 로 (ADR-002 대체)
**날짜**: 2026-12-22 · **상태**: accepted (사용자 승인 "응")
### 배경
사내 표준으로 쓸 프레임워크. 개발자에게 익숙한 SQL 매퍼, 동적 검색 조건, DBA 의 SQL 검토가 필요.
### 선택지
1. JdbcClient 유지 / 2. MyBatis (XML Mapper) / 3. JPA
### 결정
2. MyBatis 3.5.19 + mybatis-spring 3.0.6 (Spring 6 계열. 4.x 는 Spring 7, 3.0.6 은 Spring 6.2.19 로 검증된 조합). Boot starter 없이 `RootConfig` 직접 구성.
`@Mapper` + `@MapperScan(annotationClass)`, XML 은 `mapper/**`. record 는 `argNameBasedConstructorAutoMapping`. 생성 id 는 `INSERT … RETURNING`.
`${}` 는 그리드 정렬 컬럼에만 (XML 화이트리스트), LIKE 는 `SqlLike` 를 `<bind>` 로.
### 결과
Repository 클래스 3개 → Mapper 인터페이스 + XML, 서비스 시그니처 그대로. `MapperXmlTest` 로 XML ↔ 메서드 누락을 빌드에서 검출.
SQL 로그는 Mapper 로거(DEBUG 에 바인딩 값 = 개인정보 → 운영 INFO).

## ADR-019: 시스템 정보 화면은 허용 목록 + 가리기 + 관리자 + 끌 수 있게
**날짜**: 2026-12-22 · **상태**: accepted
### 배경
"보안에 위배되지 않는 한도에서" 메시지·설정·서버 환경 조회 요청.
### 결정
보여 줄 항목을 고른다 (설정은 context.properties 의 키만, 서버는 버전·수치만). 환경 변수·시스템 속성 전체·JVM 인자·경로는 제외.
키 이름 기반 `******` + 값 안 URL 계정·password 파라미터 부분 가림. 암호화 값은 복호화하지 않음.
`admin.user-ids` + `sysinfo.enabled`(끄면 404). 읽기 전용 (설정 변경·재적재 기능 없음).
### 결과
데모 로그인은 비밀번호가 없으므로 실제 인증 전에는 운영에서 끈다. 실제 권한 도입 시 `AdminAccess` 만 교체.

## ADR-020: 설정 암호화는 JDK AES-GCM + PropertySourceFactory (Jasypt 미사용)
**날짜**: 2026-12-22 · **상태**: accepted
### 선택지
1. Jasypt (+ 직접 연동) / 2. JDK `javax.crypto` 직접 (AES-256-GCM + PBKDF2) / 3. 외부 비밀 관리(Vault 등)만
### 결정
2. 의존성 없음, 인증 암호(GCM)로 위조 검출, 값마다 salt·IV. `@PropertySource(factory = EncryptablePropertySourceFactory)` 로 context.properties 만 감싸 `ENC(v1:…)` 를 지연 복호화.
마스터 비밀번호는 환경 변수/시스템 속성. 키 없음·불일치 → 기동 실패(키 이름 표시). Jasypt 는 2019 이후 갱신 없고 Spring 연동은 Boot 전용.
### 결과
운영은 서버별 마스터 비밀번호 보관이 필요. 3(Vault 등)을 쓰게 되면 환경 변수로 값을 주입하면 되고 이 기능과 함께 쓸 수 있다.

## ADR-021: URL 은 {contextRoot}/actions/{서비스ID}/…, 서비스 = 화면, 권한은 인터페이스만
**날짜**: 2026-12-22 · **상태**: accepted (사용자 요청 — "actions 다음을 서비스 ID 로 인식, 권한 제어", "화면 단위로 서비스를 통합", "권한은 정의만, 구현은 따로")
### 선택지
1. 경로 접두어 자동 부여(`PathMatchConfigurer.addPathPrefix` / 커스텀 HandlerMapping) / 2. 컨트롤러에 전체 경로를 쓰고 `@ServiceId` + 기동 시 규칙 검사 / 3. 규칙을 문서로만
### 결정
2. 주소가 코드에 그대로 보이고(검색 가능), standalone MockMvc 테스트에서도 같은 주소. 규칙 위반은 `ServiceRegistry` 가 기동 실패로 막는다.
서비스 = 화면 하나, 화면의 JSON 은 `/actions/{서비스ID}/api/…`. 공통 API(그리드)는 `@ServiceId(FROM_PATH)` + 자원 쪽 소속(XML `service`) 확인.
권한은 `ServiceAuthorizer` 인터페이스 + 기본 구현(로그인 허용)만. 서비스 ID 는 요청 속성·MDC·접속 로그 컬럼에.
### 결과
모든 화면·API·템플릿·JS·테스트·E2E 주소 변경 (호환성 깨짐, 리다이렉트 없음). JS 는 `BoardUI.url()` 로 주소 생성(contextRoot 대응).

## ADR-022: Oracle 12c 는 공용 SQL + DB 별 DDL, 드라이버는 Maven 프로필
**날짜**: 2026-12-23 · **상태**: accepted (Oracle 실서버 검증 전)
### 선택지
1. DB 별 Mapper XML 폴더 / 2. 모든 문장을 `databaseId` 로 이중 작성 / 3. 두 DB 가 모두 지원하는 표준 문법으로 SQL 하나
### 결정
3. 12c 부터 `OFFSET … FETCH` 와 IDENTITY 가 있어 가능하다. PostgreSQL 에서 매일 쓰는 SQL 이 곧 Oracle SQL 이라 한쪽만 낡지 않는다. 꼭 갈라야 할 때만 `databaseId`.
DB 종류는 설정 키를 추가하지 않고 `db.url` 로 판단 (`DbType`). 기본은 PostgreSQL, Oracle 드라이버는 `-Poracle` 에서만 포함.
### 결과
PostgreSQL 전용 문법(ILIKE, FILTER, DISTINCT ON, RETURNING)을 쓰지 않는다 — `MapperXmlTest` 가 검사. 스키마 변경 시 DDL 두 벌을 함께 고친다 — `DbTypeTest` 가 컬럼을 비교.

## ADR-023: 패키지는 {시스템}.{업무}.{계층}, 화면 스크립트 이름은 Xiper*
**날짜**: 2026-12-23 · **상태**: accepted (사용자 요청)
### 배경
계층 우선 구조(`web`, `service`, `mapper`, `domain`)라 업무 하나를 고칠 때 여러 폴더를 오가야 했다.
### 결정
`com.example.board` → `com.example.xiper.{업무}.{계층}`. 업무가 아닌 것은 `common`. 화면 스크립트와 CSS 도 `xiper-*` / `XiperUI`·`XiperPage`·`XiperGrid` 로 통일.
### 결과
이전 ADR·log·changelog·이슈에 나오는 `com.example.board`, `BoardUI`, `board-ui.js` 등은 당시 이름이다.
URL, DB 이름·계정(`board`), `BOARD_CONFIG_KEY`, `board.war`, Maven artifactId, 리소스 폴더 구조는 바꾸지 않았다.
참조 규칙은 ArchUnit 테스트(`ArchitectureTest`)로 강제한다. import 정규식 검사는 전체 클래스 이름으로 쓴 참조를 놓쳐 쓰지 않는다 (실제로 `WebConfig` → `AdminInterceptor` 가 그렇게 숨어 있었다).

## ADR-024: 첨부 파일은 공통 API + AttachmentOwner, 본문은 디스크
**날짜**: 2026-12-23 · **상태**: accepted
### 배경
첨부가 필요한 업무마다 컨트롤러·테이블을 만들면 권한·이름·크기 검사가 제각각이 된다.
### 결정
테이블 하나(`service_id` + `ref_id`)와 공통 API 를 두고, 대상 존재·권한은 업무의 `AttachmentOwner.allows(대상, 사용자, 동작)` 이 답한다. 접근 화면(`serviceId`)과 파일 소속(`storeId`)을 나눠 같은 파일을 화면마다 다른 규칙으로 다룰 수 있다. 본문은 DB 가 아니라 디스크에 UUID 이름으로 둔다. 변경은 바로 저장한다.
### 결과
`common` 이 업무를 참조하지 않는다. `ref_id` 에 외래 키가 없으므로 대상을 지울 때 업무 service 가 `deleteAll` 을 불러야 한다. 새 글은 등록 뒤에 첨부한다 (임시 파일·정리 배치가 필요 없음).

## ADR-025: 외부 연동은 RestClient·JSch 를 감싼 공통 클래스로
**날짜**: 2026-12-23 · **상태**: accepted
### 배경
연동마다 제한 시간·오류 처리·신원 확인이 달라지고, 빠뜨리면 스레드가 멈추거나 인증 정보가 샐 수 있다.
### 결정
HTTP 는 Spring `RestClient`(JDK HttpClient, 추가 라이브러리 없음), SFTP 는 `com.github.mwiede:jsch`(개발이 중단된 `com.jcraft:jsch` 의 후속). 접속 정보는 이름별 설정, 실패는 `ExternalException` 하나로.
### 결과
제한 시간과 SFTP 호스트 키 확인이 항상 켜진다. 연결 풀은 두지 않아 SFTP 는 호출마다 접속한다 — 여러 파일은 `execute` 로 묶는다.

## ADR-026: FTP 는 Commons Net 을 감싸고 FTPS 를 기본으로
**날짜**: 2026-12-23 · **상태**: accepted
### 배경
FTP·FTPS 서버(보통 21번)는 SFTP 와 프로토콜이 달라 `SftpClient` 로 접속할 수 없다. (포트만으로는 알 수 없다 — SFTP 를 21번에 둔 서버도 있다.) 일반 FTP 는 비밀번호와 파일이 암호화되지 않는다.
### 결정
`commons-net` 을 감싼 `FtpClient` 를 `SftpClient` 와 같은 메서드로 둔다. `security` 기본값은 `explicit`(FTPS)이고 일반 FTP 는 `none` 을 직접 적어야 한다. FTPS 는 JVM truststore 와 호스트 이름으로 인증서를 확인한다 (라이브러리 기본값은 유효 기간만 확인).
### 결과
TLS 를 지원하지 않는 서버에 평문으로 조용히 넘어가지 않는다. 능동(active) 모드와 데이터 연결의 TLS 세션 재사용은 지원하지 않는다.

## ADR-027: 자동완성은 공통 API 하나 + 검색 대상 빈
**날짜**: 2026-12-23 · **상태**: accepted
### 배경
사용자 검색이 필요하고 다른 대상에도 써야 한다. 목록에 보일 항목은 화면마다 다르다.
### 결정
컨트롤러와 JS 컴포넌트는 하나씩만 두고, 검색 대상은 `AutocompleteSource` 빈으로 추가한다. 내보낼 수 있는 항목은 서버가 선언하고(`fields`), 화면은 그 안에서 고른다(`data-columns`). 고른 항목만 응답에 담는다.
### 결과
새 대상에 컨트롤러·JS 가 필요 없고, 화면을 고쳐도 선언하지 않은 값은 나가지 않는다. 사용자 테이블이 없어 `app_user` 를 새로 만들었다 (로그인과는 아직 별개).
