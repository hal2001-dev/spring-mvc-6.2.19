# Troubleshooting

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../issues/resolved/](../index.md#이슈-issues), [../components/form.md](../components/form.md)

## 요약
이 프로젝트에서 실제로 겪은 증상 → 원인 → 조치.

| 증상 | 원인 | 조치 |
|---|---|---|
| 화면 500, 로그 `EL1007E: Property or field 'value' cannot be found on null` (fragments/form) | 조각 이름이 HTML 태그명(`input`) → `~{… :: input}` 이 모든 `<input>` 요소까지 선택 | 조각 이름을 태그명과 다르게 (`textField`) — [ISSUE-004](../issues/resolved/ISSUE-004.md) |
| `Instantiation of new objects and access to static classes or parameters is forbidden in this context` | Thymeleaf 3.1 제한식: th:replace 파라미터·일부 속성에서 `@빈`, `param`, `T()` 금지 | `codeGroup='X'` 로 넘기고 조각 안에서 조회 / 컨트롤러가 모델로 — [ISSUE-005](../issues/resolved/ISSUE-005.md) |
| 리다이렉트 URL 끝에 `;jsessionid=…` | 쿠키 전 첫 요청에서 컨테이너가 URL 재작성 | `SessionTrackingMode.COOKIE` 전용 — [ISSUE-001](../issues/resolved/ISSUE-001.md) |
| 서버 IP 가 `192.168.x.0` 같은 이상한 값 | Docker/VM bridge 인터페이스를 먼저 집음 | 기본 경로 IP 우선 / `server.ip` 지정 — [ISSUE-003](../issues/resolved/ISSUE-003.md) |
| `@PathVariable`·`@RequestParam` 이름을 못 찾음 (`Name for argument … not specified`) | Spring 6.1+ 는 `-parameters` 컴파일 필요 | `maven-compiler-plugin <parameters>true` (설정됨) |
| AOP 테스트에서 `JoinPointMatch was NOT bound in invocation` | `@Around("@annotation(x)")` 파라미터 바인딩 + AspectJProxyFactory | 어노테이션을 `MethodSignature` 에서 직접 읽기 (`BatchMonitorAspect`) |
| `@BatchJob` 인데 기록이 안 됨 | 같은 클래스 안 self-invocation / private 메서드 | 다른 빈에서 호출, public 메서드 |
| 테스트 컴파일 `cannot access org.hamcrest.Matcher` | MockMvc matcher 오버로드가 Hamcrest 필요 | `hamcrest` test 의존성 |
| `NoClassDefFoundError: com/jayway/jsonpath/TypeRef` | `jsonPath()` 매처에 json-path 필요 | `json-path` 2.9.0 test 의존성 |
| `hasProperty("code")` 가 record 에서 `No property` | Hamcrest 는 getter(getX)만 봄 | 커스텀 ResultMatcher (`PostControllerTest#error`) |
| 오류 JSON 본문이 비어 있음 | 테스트용 `new ObjectMapper()` 가 `OffsetDateTime` 직렬화 실패 | ErrorResponse.timestamp 를 문자열로 |
| PostgreSQL `could not determine data type of parameter $1` | `:kw IS NULL OR …` 의 null 파라미터 | 조건을 Java 에서 조립 |
| `/login` 무한 리다이렉트 | 인터셉터 제외 목록에서 `/login` 누락 | `excludePathPatterns(LOGIN_PATH, ...)` |
| 숫자 칸에 문자 → 영어 긴 오류 문구 | typeMismatch 기본 메시지 | `messages.properties` `typeMismatch.*` |
| 그리드 헤더를 눌러도 정렬·페이지 이동·검색이 반영되지 않음 (요청 URL 에 파라미터 없음) | Tabulator 에 `ajaxRequestFunc` 를 주면 `ajaxURLGenerator` 를 호출하지 않음 | 주소를 `ajaxRequestFunc(url, config, params)` 안에서 조립 — [ISSUE-008](../issues/resolved/ISSUE-008.md) |
| `sort=title,asc` 하나만 보내면 `GRID_INVALID_SORT` (detail `sort field=asc`) | `@RequestParam List<String>` 이 쉼표로 쪼갬 | `MultiValueMap` 원본 값 사용 — [ISSUE-007](../issues/resolved/ISSUE-007.md) |
| 기동 실패 `그리드 정의 오류 (…posts.xml): …` | XML 이 스키마·규칙 위반 (정상 동작: 잘못된 정의를 조용히 넘기지 않음) | 메시지의 줄 번호·필드 수정 ([grid.md](../components/grid.md#로더가-거부하는-정의-기동-실패)) |
| 그리드 링크를 누르면 수정이 안 되고 이동함 | `link` 와 `editable` 같은 컬럼 | 로더가 거부. 링크는 다른 컬럼(번호)에 |
| 트리 체크박스를 눌러도 체크가 안 바뀜 | click 핸들러에서 `preventDefault()` → 핸들러 뒤 브라우저가 상태를 되돌림 | preventDefault 하지 않고 상태만 동기화 (xiper-ui.js) |
| 레이어 팝업 조각의 `<script>` 가 안 돌아감 | innerHTML 삽입은 스크립트를 실행하지 않음 (의도) | `data-popup-value` / `data-popup-reload` / `data-popup-close` 사용 |
| 저장·삭제·로그인이 403 "보안 확인 값이 맞지 않습니다" | CSRF 토큰 없음: form 에 `th:action` 없이 `action=` 사용, 또는 직접 `fetch` 에 헤더 없음, 세션 만료로 토큰 바뀜 | `th:action`, `XiperUI.ajax` 사용 / fetch 에 `X-CSRF-TOKEN: XiperUI.csrfToken()` / 화면 새로 고침 ([security](../components/security.md)) |
| 버튼 `onclick=` 이 동작 안 함, 콘솔 "Refused to execute inline …" | CSP 가 인라인 스크립트·핸들러 차단 (의도) | 화면 스크립트 `pages/*.js` events 로 ([page-script](../components/page-script.md)) |
| 화면 스크립트가 전혀 동작 안 함 | `<body data-page>` 이름과 `define` 이름 불일치, 스크립트 미로드, 액션 이름 오타 | 콘솔의 `XiperPage[…]` 오류·경고 확인, 영역에 `data-page-ready="true"` 붙었는지 |
| 바깥 정의의 이벤트가 안쪽 영역 버튼에 반응 안 함 | 안쪽 `data-page` 영역은 그 정의 몫 (의도) | 안쪽 정의에서 `this.emit()` → 바깥 `'안쪽이름:이벤트'` |
| 메시지에 `{0}` 이나 작은따옴표가 사라짐 | MessageFormat: 인자가 있는 문구의 `'` 는 이스케이프 문자 | `''` 로 두 번 ([i18n](../components/i18n.md#주의)) |
| 화면에 `valid.post.title.required` 같은 키가 그대로 | Validator 에 MessageSource 미연결 (standalone MockMvc 테스트에서 흔함) | `TestMessages.validator()` 사용 |
| 테스트에서만 문구가 영어 | MockHttpServletRequest 기본 언어 = 영어 | `FixedLocaleResolver(Locale.KOREAN)` |
| 기동 실패 `설정 'x' 복호화 실패: … 마스터 비밀번호가 없습니다` | `ENC(...)` 값이 있는데 `BOARD_CONFIG_KEY` 없음 | 환경 변수 설정 ([config-encryption](../components/config-encryption.md)) |
| 기동 실패 `마스터 비밀번호가 다르거나 값이 손상` | 다른 환경의 키로 만든 ENC, 복사 중 잘림 | 그 서버 키로 다시 암호화 |
| `BindingException: Invalid bound statement (not found)` | Mapper 메서드에 XML id 없음, namespace 오타, XML 이 `mapper/` 밖 | id·namespace 확인. `MapperXmlTest` 에 Mapper 추가 |
| MyBatis 결과가 record 로 안 만들어짐 (`No constructor found`) | record 인자에 해당하는 컬럼이 SELECT 에 없음 | `<sql id="columns">` 에 컬럼 추가 |
| `There is no getter for property named 'name'` | 파라미터 객체가 getter 없는 클래스 (`name()` 만) | 값을 풀어서 `@Param` 으로 |
| 시스템 정보 403 | `admin.user-ids` 에 없는 ID | 설정에 ID 추가 (운영은 실제 권한 도입 후) |
| 시스템 정보 404 | `sysinfo.enabled=false` (의도) | |
| 기동 실패 `URL 규칙 위반 ({contextRoot}/actions/{서비스ID}/...)` | `@ServiceId` 와 `@RequestMapping` 불일치, /actions 주소에 `@ServiceId` 없음, ID 형식 | 메시지의 컨트롤러·주소 수정 ([service-url](../components/service-url.md)) |
| `/actions/x/…` 가 404 `NOT_FOUND` | 등록되지 않은 서비스 ID (`@ServiceId` 컨트롤러 없음) | 서비스 ID 오타 확인 |
| 그리드가 404 `GRID_NOT_FOUND` | 그리드 XML `service` 와 화면 서비스 ID 다름 | XML `service` 를 그 화면 서비스 ID 로 |
| 403 `ACCESS_DENIED` (서비스) | `ServiceAuthorizer` 가 거부 | 권한 구현·데이터 확인 |
| `XiperUI.url: 서비스 화면이 아닙니다` | /actions 가 아닌 화면(로그인 등)에서 호출 | `XiperUI.contextUrl()` 또는 두 번째 인자로 서비스 ID |
