# Testing Strategy

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../features/requirements.md](../features/requirements.md)

## 요약
`mvn test` — **142 tests, DB 불필요** (MockMvc standalone + Mockito). DB·렌더링·실제 흐름은 실서버에서 curl·psql 로 확인 (`raw/research/2026-12-22-verification.md`).

| 테스트 클래스 | 수 | 대상 |
|---|---|---|
| `post.controller.PostControllerTest` | 12 | 게시판 화면: 목록·상세·404·등록(성공/검증 실패/업무 오류)·수정·삭제·400·Accept json |
| `post.controller.PostApiControllerTest` | 7 | JSON API: 조회, 404, 필드 오류, 금지어, 깨진 JSON, 405+Allow, 500 일반 메시지 |
| `common.interceptor.ControlInterceptorTest` | 6 | 미로그인 302(원래 주소)·401 JSON·AJAX 401·통과·복귀·오픈 리다이렉트 차단 |
| `batch.service.BatchMonitorAspectTest` | 7 | 성공/실패 기록, 예외 재전파, 이름 기본값, 기록 실패 시에도 실행, 비대상, cause 체인, 소요 표시 |
| `access.filter.AccessLogFilterTest` | 5 | 기록 항목, 로그아웃 시 사용자 유지, 예외 500, 제외 경로, X-Forwarded-For |
| `post.service.PostServiceTest` | 2 | 금지어 → 저장 안 함, 없는 글 수정 |
| `common.FormMetadataTest` | 3 | 필수·maxlength·min/max 판정, 공통코드 |
| `common.grid.GridDefinitionLoaderTest` | 7 | posts.xml 로드, 스키마 위반·SQL 조각·정렬 불가 기본정렬·editable+formatter·외부 링크·XXE 거부 |
| `common.grid.GridServiceTest` | 8 | 메타(폼 검증 합치기·내부정보 숨김), 서버 정렬 변환, 기본 정렬, 정렬 화이트리스트, 페이지 상한, 출력 변환, 수정 허용 필드, 404 |
| `common.grid.format.FormattersTest` | 2 | 숫자, 상대 시간 |
| `common.grid.GridApiControllerTest` | 3 | `sort=title,asc` 단일 값이 쪼개지지 않음, 다중 정렬 순서 , 다른 서비스 주소 → GRID_NOT_FOUND |
| `common.tree.TreeNodeTest` | 2 | 평면 → 트리, 순환 |
| `common.task.TaskProgressRegistryTest` | 2 | 진행·완료·실패, 다른 사용자 차단 |
| `common.security.SecurityTest` | 6 | CSRF 토큰 없음 403·헤더/파라미터·다른 세션 토큰, 보안 헤더·nonce, 정적 파일 캐시, JSON escape, GET form 토큰 제외 |
| `common.service.ServiceRuleTest` | 4 | 주소 → 서비스 ID·API 여부, 규칙 준수 → 서비스 목록, 위반 4종 → 기동 실패 메시지, 인터셉터 404·403·요청 속성·권한 재료 |
| `common.autocomplete.AutocompleteApiControllerTest` | 5 | 고른 항목만·순서, 선언하지 않은 항목 400·없는 대상 404·권한 403, 건수 상한, id 중복 → 기동 실패 |
| `ArchitectureTest` | 5 | 패키지 참조 규칙 (ArchUnit) — [code-map](../architecture/code-map.md) |
| `common.config.DbTypeTest` | 4 | db.url → DB 종류, Oracle null 바인딩, Oracle 스크립트 문장 분리, 두 스키마의 컬럼 일치 |
| `common.config.MapperXmlTest` | 5 | Mapper XML 파싱, 인터페이스 메서드 ↔ SQL id 전부, 동적 SQL(그리드 ORDER BY·검색 조건·enum), LIKE 이스케이프 |
| `system.service.SystemInfoTest` | 4 | 값 가리기, 관리자 접근(403/404), 설정 = 파일 키만·실제 값·출처·주석, 메시지 번역 누락 |
| `common.crypto.ConfigCryptoTest` | 4 | 왕복·매번 다른 암호문, 키 불일치·위조·형식, 파일 값 지연 복호화·키 없음 오류, 화면 미복호화 |
| `common.i18n.I18nTest` | 5 | 기본 한국어, ?lang=en + 쿠키, 미지원 언어, 영어 검증·인자 메시지, 공통코드·JS 문구 |

컨트롤러 테스트는 `TestMessages.messageSource()/validator()` + `FixedLocaleResolver(KOREAN)` 로 구성한다
(MockHttpServletRequest 기본 언어가 영어라서 없으면 영어 문구가 나온다).

## 브라우저 E2E — `e2e/ui-e2e.mjs`
헤드리스 Chrome 을 DevTools Protocol 로 직접 조작 (Node 22+, 추가 설치 없음). 서버·DB 가 떠 있어야 한다.
```sh
node e2e/ui-e2e.mjs "$PWD/e2e/profile"      # 프로필은 매번 새로 (rm -rf e2e/profile)
```
검사 45항목 (첨부 6, 자동완성 4항목 포함): 로그인 리다이렉트, 그리드 렌더링·XML 컬럼·링크, **헤더 클릭 → 서버 sort**, 페이지·검색 파라미터, 셀 수정 PATCH·toast,
금지어 → 값 복원, 그리드 XSS, toast role, confirm 포커스·Esc, ajax 오류 + 추적 ID, 팝업(서버 조각·내부 검색·선택값), 화면 영역 팝업 복귀,
로딩 표시/숨김, 진행률 폴링, 트리(지연 로딩·체크 연쇄·부분 체크·키보드), CSRF 403·삭제 확인 form 토큰, 영어 화면·그리드 제목·검증 메시지·한국어 복귀,
**XiperPage**(영역 분리·정의 간 이벤트, 사용자 정의 컴포넌트, 비동기 액션 버튼 잠금, 그리드 rowClick), **시스템 정보**(비관리자 403·메뉴 숨김, 탭·비밀번호 가림·검색, 번역 누락 0·키보드·DB·SQL 목록), **11개 화면 CSP 위반 0**. 2026-12-22 전부 PASS (콘솔 오류는 의도한 404 하나).
게시글 23·22·21 을 잠깐 수정했다가 되돌린다 (실패로 중단되면 수동 복구).

이 E2E 로 잡은 버그: ajaxRequestFunc 를 주면 Tabulator 가 ajaxURLGenerator 를 안 불러 **정렬·페이지·검색 파라미터가 전송되지 않던 문제** (단위 테스트로는 못 잡음).

## 패턴
- 컨트롤러: `MockMvcBuilders.standaloneSetup(controller).setHandlerExceptionResolvers(new GlobalExceptionResolver(mapper, true))`
- JSON: `setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))` + `jsonPath`
- record 모델 검사: `PostControllerTest#error(Consumer<ErrorResponse>)` (Hamcrest `hasProperty` 는 record 미지원)
- AOP: `AspectJProxyFactory` + mock recorder

## 빈 곳 (roadmap)
- 저장소 SQL 통합 테스트 (Testcontainers PostgreSQL)
- **Oracle 12c 실행 확인** — SQL·DDL·드라이버를 실제 Oracle 에서 돌려 본 적이 없다
- Thymeleaf 렌더링 테스트 (폼 조각·오류 화면) — 지금은 실서버·E2E 확인
- E2E 를 `mvn verify` 단계에 연결 (지금은 수동 실행)
- 전체 컨텍스트 기동 테스트 (`@SpringJUnitWebConfig(RootConfig, WebConfig)`)
