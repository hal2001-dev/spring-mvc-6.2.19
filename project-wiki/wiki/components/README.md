# 공통 컴포넌트 — 목록과 선택 가이드

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../onboarding/new-screen.md](../onboarding/new-screen.md), [../architecture/request-flow.md](../architecture/request-flow.md), [../architecture/code-map.md](../architecture/code-map.md)

## 요약
새 화면·API·배치를 만들 때 직접 구현하지 말고 아래 컴포넌트를 쓴다. 모두 이 프로젝트에서 실제 동작을 확인했다
(`raw/research/2026-12-22-verification.md`). 처음이면 [새 화면 만들기](../onboarding/new-screen.md) 부터.

## 컴포넌트 목록

| 컴포넌트 | 무엇을 해 주나 | 개발자가 할 일 | 문서 |
|---|---|---|---|
| **폼 컴포넌트** `fragments/form.html` | input·textarea·select·radio·checkbox 를 라벨·필수표시·오류·접근성까지 같은 모양으로 | `th:replace` 한 줄 | [form.md](form.md) |
| **공통코드** `CodeService` (`@codes`) | select·radio·checkbox 선택지, 코드→이름 변환, 값 검증 | 그룹 이름만 지정 | [common-code.md](common-code.md) |
| **예외 처리** `ErrorCode` / `BusinessException` / `GlobalExceptionResolver` | 사용자 메시지·로그·JSON/화면 출력 통일 | `throw new BusinessException(ErrorCode.X, "상세")` | [exception.md](exception.md) |
| **로그인 체크** `ControlInterceptor` | 미로그인 → 로그인 화면(또는 401 JSON), 로그인 후 원래 화면 | 공개 경로만 제외 목록에 추가 | [login-interceptor.md](login-interceptor.md) |
| **배치 모니터링** `@BatchJob` | 시작/종료/서버/성공여부/오류원인 기록, `/actions/batch-monitor` 화면 | 메서드에 어노테이션 | [batch-job.md](batch-job.md) |
| **접속 로그** `AccessLogFilter` | 모든 요청의 시간·IP·사용자·수행시간·상태 기록, traceId | 없음 (자동) | [access-log.md](access-log.md) |
| **페이징** `PageResult` | 목록 페이지 계산·페이지 번호 블록 | 서비스에서 생성, 템플릿 마크업 복사 | [paging.md](paging.md) |
| **그리드** `grids/*.xml` + Tabulator | 서버 정렬·페이징, 컬럼(제목·정렬·변환 Class·넓이·수정 가능)을 XML 로 관리, 셀 수정 | XML 1개 + `GridDataProvider` 1개 + div | [grid.md](grid.md) |
| **UI 컴포넌트** `XiperUI` | toast, alert/confirm, 레이어 팝업, ajax 로딩, 진행률, 트리 | `XiperUI.xxx()` 호출 (모든 화면에 로드됨) | [ui.md](ui.md) |
| **화면 스크립트** `XiperPage` | 화면 JS 를 정의·생성·이벤트·액션으로 한 파일에. 컴포넌트 여러 개, 사용자 정의 컴포넌트, 버튼 잠금·오류 창 자동 | `pages/{화면}.js` + `<body data-page>` | [page-script.md](page-script.md) |
| **첨부 파일** | 순번·파일명·사이즈 표. 업로드·순서 변경·삭제·다운로드 | `AttachmentOwner` + `~{fragments/attachment :: box(refId, readonly)}` | [attachment.md](attachment.md) |
| **자동완성** | 검색해서 고르는 입력칸 (사용자 검색). 보일 항목은 화면에서 지정 | `AutocompleteSource` + `data-component="autocomplete"` | [autocomplete.md](autocomplete.md) |
| **외부 연동** | HTTP API 호출, SFTP·FTP(FTPS) 송수신. 제한 시간·오류·로그 통일 | 설정 `http.{이름}.*`·`sftp.{이름}.*`·`ftp.{이름}.*` + `HttpApiClients`/`SftpClients`/`FtpClients` 주입 | [external.md](external.md) |
| **보안** CSRF·CSP | 토큰 자동(form·ajax), 보안 헤더, 인라인 스크립트 차단 | `th:action`, `XiperUI.ajax`, 인라인 JS 금지 | [security.md](security.md) |
| **URL·서비스 ID·권한** | `/actions/{서비스ID}/…` 규칙(기동 시 검사), 서비스별 권한 연결점, 접속 로그 서비스 ID | `@ServiceId` + `@RequestMapping("/actions/…")`, `XiperUI.url()` | [service-url.md](service-url.md) |
| **데이터 접근** MyBatis | Mapper 인터페이스 + XML, 동적 검색, LIKE 이스케이프, 그리드 정렬 | `@Mapper` + `mapper/*.xml` | [mybatis.md](mybatis.md) |
| **시스템 정보** | 서버 환경·설정·메시지·공통코드·그리드·SQL 조회 (관리자) | `/actions/system-info`, `admin.user-ids` | [system-info.md](system-info.md) |
| **설정 암호화** | context.properties `ENC(...)` | `ConfigCrypto encrypt` + `BOARD_CONFIG_KEY` | [config-encryption.md](config-encryption.md) |
| **다국어** messages | ko(기본)/en, `?lang=`, 쿠키 | `#{키}`, `{valid.…}`, `Flash.message`, `t('js.…')` | [i18n.md](i18n.md) |

## 상황별로 고르기

| 하고 싶은 것 | 쓸 것 |
|---|---|
| 입력 화면 만들기 | 폼 컴포넌트 + 검증 어노테이션(폼 클래스) + 공통코드 |
| "없는 글", "권한 없음" 같은 업무 오류 알리기 | `BusinessException` + `ErrorCode` 에 코드 추가 |
| 화면과 JSON API 를 같은 서비스로 | 서비스는 예외만 던지고, 출력 형식은 리졸버가 결정 |
| 로그인 없이 열려야 하는 화면 추가 | `WebConfig#addInterceptors` 제외 경로 |
| 정기 작업 추가 | `@BatchJob` + `@Scheduled(cron = "${...}")` + `context.properties` 에 cron 키 |
| 정렬·페이징·수정되는 목록 | 그리드 (`grids/{id}.xml`) |
| 결과 알림 / 꼭 확인받기 | `XiperUI.toast` / `XiperUI.confirm` |
| 검색해서 하나 고르는 창 | `XiperUI.popup({url})` + 서버 조각 (`data-popup-value`) |
| 메뉴·조직·카테고리 계층 | `XiperUI.tree` + `TreeNode.build` / `lazy` |
| 오래 걸리는 서버 작업 | `TaskProgressRegistry` + `XiperUI.pollProgress` |
| 사용자가 "오류 났어요" 라고 할 때 | 오류 화면의 **추적 ID** → `/actions/access-monitor?traceId=` + 서버 로그 검색 |

## 공통 규칙
- 검증 규칙은 **폼 클래스의 어노테이션 한곳**에만 쓴다. 화면 required/maxlength 는 거기서 자동으로 나온다.
- 사용자 메시지는 `ErrorCode` 또는 검증 어노테이션 `message` 에 쓴다. 컨트롤러에서 문자열을 만들지 않는다.
- 출력은 `th:text`(자동 escape). `th:utext` 금지 (ADR-010). JS 는 `textContent` (XiperUI·그리드가 이미 그렇게 함).
- 화면 JSON 호출은 `fetch` 대신 `XiperUI.ajax` (로딩·401·오류 메시지 통일).
- 세션의 로그인 사용자 키는 `RequestContext.LOGIN_USER`("loginUser") 하나만 쓴다.
