# Changelog

**상태**: active
**마지막 업데이트**: 2026-12-23

## 2026-12-23
### 변경
- `AttachmentOwner`: `checkReadable/checkWritable(refId)` → `allows(refId, userId, action)`, `storeId()` 추가. 첨부 목록 응답에 `actions`, 허용된 버튼만 표시
### 추가
- 자동완성: `common/autocomplete/*`, 컴포넌트 `autocomplete`, API `/actions/{서비스ID}/api/autocomplete/{대상}`, 사용자 검색(`users`), 테이블 `app_user`(PostgreSQL·Oracle, 비어 있으면 샘플 13명)
- 배치 실행 이력에 클래스·메서드: `batch_execution.class_name`·`method_name` (기동 시 `ALTER`, `db.init.enabled=false` 면 배포 전에 직접 실행)
- 외부 연동 FTP·FTPS: `FtpClient(s)`, 설정 `ftp.{이름}.*`, 의존성 `commons-net` (테스트용 `ftpserver-core`)
- 외부 연동: `HttpApiClient(s)`, `SftpClient(s)`, `ExternalException`, `ErrorCode` `EXTERNAL_ERROR`·`EXTERNAL_TIMEOUT`, 의존성 `com.github.mwiede:jsch` (테스트용 `sshd-sftp`)
- 첨부 파일: `common/file/*`, 테이블 `attachment`(PostgreSQL·Oracle), 공통 API `/actions/{서비스ID}/api/files/{refId}`, 컴포넌트 `attachment`(확장자 아이콘 포함), 설정 `file.*`, `ErrorCode` `FILE_*` 6개. 게시글 상세·수정 화면에 적용
- `XiperUI.request/ajax`: body 가 `FormData` 면 multipart 로 전송
- `_method` 변환 필터는 `/api/` 주소에서, 언어 전환은 업로드 요청에서 건너뜀 (본문을 로그인 검사 뒤에 해석)
- `ArchitectureTest` (ArchUnit 1.5.1, test 범위): 패키지 참조 규칙 5개
### 변경
- `AdminInterceptor` 등록을 `WebConfig` 에서 `system/controller/SystemWebConfigurer` 로 이동 (동작 동일)

### 변경 (호환성 깨짐)
- Java 패키지 `com.example.board` → `com.example.xiper.{업무}.{계층}` (ADR-023, 위치는 [code-map](architecture/code-map.md)). Mapper namespace, 그리드 `formClass`·`formatter`, logback 로거 이름도 변경
- `board-{ui,page,grid}.js` → `xiper-{ui,page,grid}.js`, `board-ui.css` → `xiper-ui.css`, CSS 클래스 `board-grid` → `xiper-grid`
- 전역 객체 `BoardUI`·`BoardPage`·`BoardGrid` → `XiperUI`·`XiperPage`·`XiperGrid`, `BOARD_MESSAGES` → `XIPER_MESSAGES` (예전 이름 없음)

### 추가
- Oracle 12c 옵션 (기본은 PostgreSQL): Maven 프로필 `oracle`, `DbType`, `db/oracle/{schema,data,create-user}.sql`, `GeneratedKey`
### 변경
- Mapper XML 을 PostgreSQL·Oracle 공용 SQL 로 변경. `PostMapper#insert`·`BatchExecutionMapper#insertRunning` 은 default 메서드 (호출하는 쪽은 그대로), SQL id 는 `insertRow`·`insertRunningRow`

## 2026-12-22
### 변경 (호환성 깨짐) — URL 규칙 `{contextRoot}/actions/{서비스ID}/…`
- 모든 화면·API 주소 변경 (예전 주소 404, 리다이렉트 없음): `/posts` → `/actions/post`, `/api/posts` → `/actions/post/api/posts`, `/grids/posts` → `/actions/post-grid`, `/api/grids/{id}` → `/actions/{서비스ID}/api/grids/{id}`, `/batch` → `/actions/batch-monitor`, `/monitor/access` → `/actions/access-monitor`, `/admin/system` → `/actions/system-info`, `/samples/form` → `/actions/sample-form`, `/samples/ui`·`/api/samples/*` → `/actions/sample-ui`·`/actions/sample-ui/api/*`
- 그리드 XML `service` 속성 필수, grid link `/actions/post/{id}`
### 추가
- `@ServiceId`, `ServiceRegistry`(기동 시 규칙 검사), `ServiceInterceptor`, `ServiceAuthorizer`(+기본 `LoggedInServiceAuthorizer`), `ServicePaths`, `BoardUI.url/contextUrl/serviceId`, head `meta service-id/context-path`
- 접속 로그 `service_id` 컬럼·검색, 로그 패턴 `[serviceId]`, messages `service.{ID}`, 시스템 정보 "서비스" 탭
- 시스템 정보 `/admin/system` (서버 환경·설정·메시지·공통코드·그리드·SQL, 관리자·읽기 전용), `AdminAccess`·`AdminInterceptor`·`Masking`, 설정 `sysinfo.enabled`·`admin.user-ids`, `ErrorCode.ACCESS_DENIED`, 메뉴 "시스템 정보"(관리자만)
- 설정 암호화 `ENC(v1:…)`: `ConfigCrypto`(+명령행 도구), `EncryptablePropertySourceFactory`, 환경 변수 `BOARD_CONFIG_KEY`
- MyBatis 3.5.19 + mybatis-spring 3.0.6, `SqlLike`, `MapperXmlTest`
### 변경 (호환성 깨짐)
- `PostRepository`·`AccessLogRepository`·`BatchExecutionRepository` → `PostMapper`·`AccessLogMapper`·`BatchExecutionMapper` (인터페이스 + `resources/mapper/*.xml`). `JdbcClient` 빈 제거. `BatchExecutionMapper#insertRunning` 은 ServerInfo 대신 이름·IP·PID 를 받음
- `logback.xml`: `org.springframework.jdbc.core` → Mapper 로거
- messages_en: `code.INTEREST.JAVA/SPRING` 추가 (시스템 정보 화면이 찾은 누락)
- 화면 스크립트 틀 `board-page.js` (BoardPage.define/component/mount), 기본 컴포넌트 grid·tree·progress, 사용자 정의 예 `components/file-upload.js`, 화면 스크립트 `pages/{samples-ui,memo-box,posts-grid,samples-form,batch-monitor}.js`
- `BoardGrid.create` 옵션 `onSaved`, `BoardUI.ajax` 오류에 `alerted` 표시, 팝업 조각 안 `data-page` 자동 시작·정리
- 보안: CSRF 토큰(`CsrfInterceptor`·`CsrfRequestDataValueProcessor`·`/api/csrf`), `SecurityHeaderFilter`(CSP nonce·nosniff·DENY·Referrer-Policy·no-store), 세션 쿠키 HttpOnly·SameSite=Lax, Jackson `HtmlCharacterEscapes`, `ErrorCode.CSRF_INVALID`, `data-confirm`·`data-history-back`
- 다국어: `messages(_en).properties`, `Messages`(@i18n), `?lang=` + 쿠키, 검증·오류·공통코드·그리드 titleKey·출력 변환·JS 문구 다국어, `Flash.message`, `BusinessException` 메시지 키
### 변경
- 템플릿 인라인 스크립트 → `/js/pages/*.js` (CSP)
- UI 컴포넌트 `BoardUI`: toast, alert/confirm/errorAlert, 레이어 팝업(서버 조각·화면 영역), ajax + 전체 로딩, 진행률(+서버 폴링), 트리(지연 로딩·체크·키보드)
- `TreeNode`, `TaskProgressRegistry`, `/samples/ui`, 메뉴 "UI 견본"
- 그리드: `grids/*.xml` + `grid.xsd`, `GridService`/`GridRegistry`/`GridDefinitionLoader`, `GridDataProvider`, 출력 변환 Class 4종, `/api/grids/{id}/{meta,data,rows/{key}}`, `board-grid.js`, Tabulator 6.7.1, `/grids/posts`, 메뉴 "그리드"
- 그리드 `sortMode` (server 기본 / client)
- `ErrorCode`: `GRID_NOT_FOUND`, `GRID_INVALID_SORT`, `GRID_FIELD_NOT_EDITABLE`
- `RootConfig#validator`, `FormMetadata` 클래스 기반 메서드, `CodeService#groupNames`
- 설정 `grid.reload`; 정적 경로 `/js/**`, `/vendor/**` (인터셉터·접속 로그 제외)
- 브라우저 E2E `e2e/ui-e2e.mjs`
- 폼 컴포넌트, 공통코드, 위키
### 수정
- ISSUE-001 ~ 008
### 최초
- 게시판, 배치 모니터링, 예외 리졸버, 접속 모니터링, 로그인 Interceptor, context.properties
