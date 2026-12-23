# Code Map

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [request-flow.md](request-flow.md), [../features/requirements.md](../features/requirements.md), ADR-023

## 요약
패키지는 `com.example.xiper.{업무}.{계층}`. 경로는 `src/main/java/com/example/xiper/` 생략.

```
com.example.xiper                 시스템
├── post                          게시글: controller / service / mapper / domain / exception
├── access                        접속 모니터링: controller / service / mapper / domain / filter
├── batch                         배치 모니터링: controller / service / mapper / domain
├── system                        시스템 정보: controller / service
├── user                          사용자: service / mapper / domain (화면 없음, 자동완성 검색 대상)
├── login                         로그인: controller
├── sample                        견본 화면: controller / domain
└── common                        업무가 아닌 공통
    ├── config                    WebAppInitializer, RootConfig, BatchConfig, WebConfig, DbType
    ├── exception, error          ErrorCode·BusinessException / GlobalExceptionResolver·ErrorResponse
    ├── file                      첨부 파일 (API·서비스·저장소, 업무는 AttachmentOwner 구현)
    ├── autocomplete              자동완성 (API·서비스, 업무는 AutocompleteSource 구현)
    ├── http, sftp, ftp           외부 연동 (HttpApiClient / SftpClient / FtpClient)
    ├── grid, grid.format         그리드 (XML 정의·서비스·API) / 출력 변환 Class
    ├── security, interceptor     CSRF·보안 헤더 / 로그인 체크(ControlInterceptor)
    ├── service                   @ServiceId, URL 규칙 검사, ServiceAuthorizer
    ├── batch                     @BatchJob (작업 자체는 각 업무의 service 에)
    ├── paging, form, code, i18n  PageResult / FormMetadata / 공통코드 / 다국어
    └── crypto, json, sql, task, tree, web
```

## 규칙
`ArchitectureTest`(ArchUnit)가 `mvn test` 에서 검사한다. 업무 이름을 적지 않아 새 업무도 자동으로 대상이 된다.
1. `common` 은 업무 코드를 참조하지 않는다.
2. 다른 업무는 `service` 와 `domain` 만 참조한다 (지금은 `sample` → `PostService` 한 곳).
3. 업무끼리 순환 참조하지 않는다.
4. `controller` 는 `mapper` 를 직접 부르지 않는다.
5. `service`·`mapper` 는 `controller` 를 참조하지 않는다.

검사하지 못하는 것: 문자열로 연결된 참조(Mapper XML namespace, 그리드 XML provider, 빈 이름), SQL 의 다른 업무 테이블 조회.

그 밖의 약속
- 업무 전용 인터셉터는 `WebConfig` 가 아니라 그 업무의 `WebMvcConfigurer` 에서 `order(1)` 이상으로 등록한다 (예: `SystemWebConfigurer`).
- 배치 작업은 데이터를 가진 업무의 `service` 에 둔다.
- 패키지는 업무 단위, URL 의 서비스 ID 는 화면 단위다 (`post` 업무에 서비스 ID `post`, `post-grid`).

## Java

| 패키지 | 클래스 | 설명 |
|---|---|---|
| `post/controller` | `GridPageController`, `PostApiController`, `PostController` | 게시판 화면·JSON API, 그리드 화면 |
| `post/domain` | `Post`, `PostForm` | 조회 record, 입력 폼 |
| `post/exception` | `ForbiddenWordException`, `PostNotFoundException` |  |
| `post/mapper` | `PostMapper` |  |
| `post/service` | `PostAttachmentOwner`, `PostGridProvider`, `PostService`, `PostStatisticsJob` | 조회수·금지어 규칙, 그리드 제공자, 통계 배치 |
| `access/controller` | `AccessMonitorController` |  |
| `access/domain` | `AccessLog`, `AccessLogSearch`, `AccessStats` |  |
| `access/filter` | `AccessLogFilter` | 요청별 접속 정보 수집 |
| `access/mapper` | `AccessLogMapper` |  |
| `access/service` | `AccessLogCleanupJob`, `AccessLogWriter`, `AccessMonitorService` | 비동기 저장, 집계·검색, 보관 기간 정리 배치 |
| `batch/controller` | `BatchMonitorController` |  |
| `batch/domain` | `BatchExecution`, `BatchFormats`, `BatchJobSummary`, `BatchStatus` |  |
| `batch/mapper` | `BatchExecutionMapper` |  |
| `batch/service` | `BatchExecutionRecorder`, `BatchHistoryCleanupJob`, `BatchMonitorAspect`, `BatchMonitorService`, `ExternalSyncDemoJob` | @BatchJob 감싸기(@Aspect), 이력 기록, 정리·데모 배치 |
| `system/controller` | `AdminInterceptor`, `SystemInfoController`, `SystemWebConfigurer` | 화면, 관리자 검사와 등록 |
| `system/service` | `AdminAccess`, `Masking`, `SystemInfoService` | 조회 항목, 접근 규칙, 값 가리기 ([system-info.md](../components/system-info.md)) |
| `user/service`, `user/mapper`, `user/domain` | `UserAutocompleteSource`, `UserMapper`, `User` | 사용자 검색 |
| `login/controller` | `LoginController` |  |
| `sample/controller` | `SampleFormController`, `SampleUiController` | 폼·UI 견본 |
| `sample/domain` | `SampleForm` |  |
| `common` | `RequestContext`, `ServerInfo` | 서버 이름·IP / traceId·세션 키 |
| `common/autocomplete` | `AutocompleteApiController`, `AutocompleteItem`, `AutocompleteService`, `AutocompleteSource` | 자동완성 ([autocomplete.md](../components/autocomplete.md)) |
| `common/batch` | `BatchJob` | 배치 표시 어노테이션 ([batch-job.md](../components/batch-job.md)) |
| `common/code` | `CodeItem`, `CodeService` | 공통코드 (`@codes`) |
| `common/config` | `BatchConfig`, `DbType`, `RootConfig`, `WebAppInitializer`, `WebConfig` | 기동 구성. `DbType`: db.url → 드라이버·스크립트 |
| `common/crypto` | `ConfigCrypto`, `EncryptablePropertySourceFactory` | 설정 암호화 ([config-encryption.md](../components/config-encryption.md)) |
| `common/error` | `ErrorResponse`, `GlobalExceptionResolver` | 예외 → 화면/JSON ([exception.md](../components/exception.md)) |
| `common/exception` | `BusinessException`, `ErrorCode`, `ExternalException` |  |
| `common/file` | `Attachment`, `AttachmentApiController`, `AttachmentList`, `AttachmentMapper`, `AttachmentOwner`, `AttachmentService`, `FileStorage` | 첨부 파일 ([attachment.md](../components/attachment.md)) |
| `common/form` | `FormMetadata` | 검증 어노테이션 → 입력 속성 (`@formMeta`) |
| `common/grid` | `GridApiController`, `GridColumn`, `GridDataProvider`, `GridDefinition`, `GridDefinitionLoader`, `GridFormatter`, `GridQuery`, `GridRegistry`, `GridService`, `GridSort`, `GridValidationException`, `RowReader` | 그리드 ([grid.md](../components/grid.md)) |
| `common/grid/format` | `CodeLabelFormatter`, `DateTimeFormatter`, `NumberFormatter`, `RelativeTimeFormatter` | 출력 변환 Class |
| `common/http` | `HttpApiClient`, `HttpApiClients`, `HttpApiException` | 외부 HTTP API ([external.md](../components/external.md)) |
| `common/sftp` | `RemoteFile`, `SftpClient`, `SftpClients`, `SftpFailure`, `SftpSession` | 외부 SFTP |
| `common/ftp` | `FtpClient`, `FtpClients`, `FtpFailure`, `FtpSession` | 외부 FTP·FTPS (`RemoteFile` 은 `common/sftp` 것을 함께 씀) |
| `common/i18n` | `Messages`, `SupportedLocaleChangeInterceptor` | 다국어 ([i18n.md](../components/i18n.md)) |
| `common/interceptor` | `ControlInterceptor` | 로그인 체크 ([login-interceptor.md](../components/login-interceptor.md)) |
| `common/json` | `HtmlCharacterEscapes` | JSON escape |
| `common/paging` | `PageResult` | 페이징 결과 ([paging.md](../components/paging.md)) |
| `common/security` | `CsrfController`, `CsrfInterceptor`, `CsrfRequestDataValueProcessor`, `CsrfToken`, `SecurityHeaderFilter` | CSRF·보안 헤더 ([security.md](../components/security.md)) |
| `common/service` | `LoggedInServiceAuthorizer`, `ServiceAuthorizer`, `ServiceId`, `ServiceInterceptor`, `ServicePaths`, `ServiceRegistry`, `ServiceRequest` | 서비스 ID·URL 규칙·권한 ([service-url.md](../components/service-url.md)) |
| `common/sql` | `GeneratedKey`, `SqlLike` | LIKE 패턴, 생성 id ([mybatis.md](../components/mybatis.md)) |
| `common/task` | `TaskProgress`, `TaskProgressRegistry` | 작업 진행률 (메모리) |
| `common/tree` | `TreeNode` | 트리 노드 JSON |
| `common/web` | `Flash` | 다음 화면에 보일 메시지 |

## 리소스 (`src/main/resources`)

| 파일 | 역할 |
|---|---|
| `context.properties` | 기본 설정 ([config/files.md](../config/files.md)) |
| `messages.properties` | typeMismatch 문구 |
| `logback.xml` | `[%X{traceId:--}]` 패턴, JDBC SQL DEBUG |
| `db/oracle/*.sql` | Oracle 12c 용 스키마·샘플 글·계정 생성 예 |
| `db/schema.sql`, `db/data.sql` | 테이블 4개, 샘플 글 23건 (비어 있을 때만) |
| `mapper/*.xml` | MyBatis SQL (PostgreSQL·Oracle 공용) |
| `templates/fragments/common.html` | head, header(메뉴·로그인 상태), flash |
| `templates/fragments/form.html` | 폼 컴포넌트 ([components/form.md](../components/form.md)) |
| `templates/posts/{list,detail,form}.html` | 게시판 |
| `templates/batch/monitor.html`, `monitor/access.html` | 모니터링 |
| `templates/login.html`, `error/error.html`, `samples/form.html` | 로그인, 오류, 폼 견본 |
| `grids/grid.xsd`, `grids/posts.xml` | 그리드 정의 ([grid.md](../components/grid.md)) |
| `templates/grids/posts.html` | 그리드 견본 |
| `templates/samples/ui.html`, `samples/popup-posts.html` | UI 견본, 팝업 조각 |
| `static/css/style.css` | 전체 스타일 (절 단위 주석) |
| `static/css/xiper-ui.css`, `static/js/xiper-ui.js` | UI 컴포넌트 ([ui.md](../components/ui.md)) |
| `static/js/xiper-grid.js` | 그리드 (XML 메타 → Tabulator) |
| `static/js/xiper-page.js` | 화면 스크립트 틀 XiperPage + 기본 컴포넌트 grid·tree·progress ([page-script.md](../components/page-script.md)) |
| `static/js/pages/*.js` | 화면별 스크립트 (정의·생성·이벤트·액션) |
| `static/js/components/*.js` | 사용자 정의 컴포넌트 (`attachment.js` 첨부 파일, `autocomplete.js` 자동완성, `file-upload.js` 예) |
| `messages*.properties` | 다국어 ([i18n.md](../components/i18n.md)) |
| `static/vendor/tabulator/6.7.1/` | Tabulator min.js·css·LICENSE (MIT) |

프로젝트 루트 `e2e/ui-e2e.mjs`: 헤드리스 Chrome(CDP) 브라우저 검증 스크립트 ([testing/strategy.md](../testing/strategy.md)).
