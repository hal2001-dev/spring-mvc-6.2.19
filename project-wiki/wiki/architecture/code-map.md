# Code Map

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [request-flow.md](request-flow.md), [../features/requirements.md](../features/requirements.md)

## 요약
패키지 `com.example.board` 기준 파일 ↔ 역할. 경로는 `src/main/java/com/example/board/` 생략.

| 패키지 / 파일 | 역할 |
|---|---|
| **config** | |
| `WebAppInitializer` | web.xml 대체. DispatcherServlet `/`, Filter 3개, 세션 추적 COOKIE 전용 |
| `RootConfig` | `@PropertySource(context.properties)`, HikariDataSource, MyBatis SqlSessionFactory + `@MapperScan`, TxManager, `ENC()` 복호화 PropertySource, MessageSource, `validator`(서비스 계층 검증), DB 초기화(schema/data.sql) |
| `BatchConfig` | `@EnableScheduling`, `@EnableAspectJAutoProxy`, `taskScheduler`(4) |
| `WebConfig` | `@EnableWebMvc`, Thymeleaf, ObjectMapper, `addInterceptors`, `extendHandlerExceptionResolvers`, 정적 `/css/** /js/** /vendor/**` |
| **common** | |
| `ServerInfo` | 서버 이름·IP(기본 경로)·PID |
| `RequestContext` | `TRACE_ID`, `ERROR_CODE`, `LOGIN_USER` 키, `newTraceId()` |
| `code/CodeService`, `CodeItem` | 공통코드 (`@codes`) |
| `form/FormMetadata` | 검증 어노테이션 → required/maxlength/min/max (`@formMeta`, 객체·클래스 둘 다) |
| `tree/TreeNode` | 트리 노드 JSON, `build`(평면 → 트리) ([ui.md](../components/ui.md)) |
| `task/TaskProgressRegistry`, `TaskProgress` | 서버 작업 진행률 (메모리) |
| **grid** | `GridDefinitionLoader`(XML·XSD), `GridRegistry`, `GridService`, `GridDefinition`, `GridColumn`, `GridSort`, `GridQuery`, `GridDataProvider`, `GridFormatter`, `GridValidationException`, `RowReader` ([grid.md](../components/grid.md)) |
| `grid/format` | 출력 변환 Class: `NumberFormatter`, `DateTimeFormatter`, `RelativeTimeFormatter`, `CodeLabelFormatter` |
| `service/grid` | `PostGridProvider` (`postGridProvider`) |
| **domain / repository / service** | 게시판 |
| `Post`(record), `PostForm`, `PageResult` | |
| `mapper/PostMapper` + `resources/mapper/PostMapper.xml` | MyBatis SQL, LIKE 이스케이프(`SqlLike`), `<where><if>`, `findGridPage`(서버 정렬) ([mybatis](../components/mybatis.md)) |
| `PostService` | 조회수, 금지어 규칙, PostNotFound |
| **exception** | `ErrorCode`, `BusinessException`, `PostNotFoundException`, `ForbiddenWordException` |
| **batch** | `BatchJob`, `BatchMonitorAspect`, `BatchExecutionRecorder`, `BatchExecutionMapper`, `BatchFormats`, `BatchMonitorService`, `BatchStatus`, `BatchExecution`, `BatchJobSummary` |
| `batch/job` | `PostStatisticsJob`, `ExternalSyncDemoJob`, `BatchHistoryCleanupJob`, `AccessLogCleanupJob` |
| **access** | `AccessLogFilter`, `AccessLogWriter`, `AccessLogMapper`, `AccessMonitorService`, `AccessLog`, `AccessStats`, `AccessLogSearch` |
| **web** | `PostController`, `LoginController`, `BatchMonitorController`, `AccessMonitorController`, `GridPageController` |
| `web/api` | `PostApiController` (`/actions/post/api/posts`), `GridApiController` (`/actions/{서비스ID}/api/grids/{id}/…`) |
| `web/error` | `GlobalExceptionResolver`, `ErrorResponse` |
| `web/interceptor` | `ControlInterceptor` |
| `web/sample` | `SampleFormController`, `SampleForm` (폼 견본), `SampleUiController` (UI 견본·트리·진행률·팝업 조각) |

## 리소스 (`src/main/resources`)

| 파일 | 역할 |
|---|---|
| `context.properties` | 기본 설정 ([config/files.md](../config/files.md)) |
| `messages.properties` | typeMismatch 문구 |
| `logback.xml` | `[%X{traceId:--}]` 패턴, JDBC SQL DEBUG |
| `config/DbType` | db.url → 드라이버·기동 스크립트 선택 (PostgreSQL / Oracle) |
| `db/oracle/*.sql` | Oracle 12c 용 스키마·샘플 글·계정 생성 예 |
| `db/schema.sql`, `db/data.sql` | 테이블 3개, 샘플 글 23건 (비어 있을 때만) |
| `templates/fragments/common.html` | head, header(메뉴·로그인 상태), flash |
| `templates/fragments/form.html` | 폼 컴포넌트 ([components/form.md](../components/form.md)) |
| `templates/posts/{list,detail,form}.html` | 게시판 |
| `templates/batch/monitor.html`, `monitor/access.html` | 모니터링 |
| `templates/login.html`, `error/error.html`, `samples/form.html` | 로그인, 오류, 폼 견본 |
| `grids/grid.xsd`, `grids/posts.xml` | 그리드 정의 ([grid.md](../components/grid.md)) |
| `templates/grids/posts.html` | 그리드 견본 |
| `templates/samples/ui.html`, `samples/popup-posts.html` | UI 견본, 팝업 조각 |
| `static/css/style.css` | 전체 스타일 (절 단위 주석) |
| `static/css/board-ui.css`, `static/js/board-ui.js` | UI 컴포넌트 ([ui.md](../components/ui.md)) |
| `static/js/board-grid.js` | 그리드 (XML 메타 → Tabulator) |
| `static/js/board-page.js` | 화면 스크립트 틀 BoardPage + 기본 컴포넌트 grid·tree·progress ([page-script.md](../components/page-script.md)) |
| `static/js/pages/*.js` | 화면별 스크립트 (정의·생성·이벤트·액션) |
| `static/js/components/*.js` | 사용자 정의 컴포넌트 (`file-upload.js` 예) |
| `web/security/*`, `common/json/HtmlCharacterEscapes` | CSRF·보안 헤더·JSON escape ([security.md](../components/security.md)) |
| `messages*.properties`, `common/i18n/Messages`, `web/i18n/*`, `web/Flash` | 다국어 ([i18n.md](../components/i18n.md)) |
| `static/vendor/tabulator/6.7.1/` | Tabulator min.js·css·LICENSE (MIT) |

프로젝트 루트 `e2e/ui-e2e.mjs`: 헤드리스 Chrome(CDP) 브라우저 검증 스크립트 ([testing/strategy.md](../testing/strategy.md)).
| **admin** | `AdminAccess`, `Masking`, `SystemInfoService` + `web/admin/{AdminInterceptor,SystemInfoController}` — 시스템 정보 ([system-info](../components/system-info.md)) |
| `common/crypto` | `ConfigCrypto`(AES-GCM + 명령행 도구), `EncryptablePropertySourceFactory` ([config-encryption](../components/config-encryption.md)) |
| `common/sql/SqlLike` | LIKE 패턴 이스케이프 (Mapper XML 에서 호출) |
| `resources/mapper/*.xml` | MyBatis SQL |
