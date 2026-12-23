# Requirements Traceability

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../roadmap.md](../roadmap.md), [../architecture/code-map.md](../architecture/code-map.md), [../testing/strategy.md](../testing/strategy.md)

## 요약
사용자 요구(`raw/requirements/2026-12-22-user-requests.md`) ↔ 구현 ↔ 검증.

| ID | 요구 | 상태 | 구현 위치 | 검증 |
|---|---|---|---|---|
| FR-1 | Spring MVC 6.2.19 / JDK 17 / PostgreSQL 게시판 (목록·검색·페이징·등록·수정·삭제·조회수) | done | `PostController`, `PostService`, `PostMapper`(+XML), `templates/posts/*` | PostControllerTest 12, 실서버 CRUD |
| FR-2 | 포트는 상위 PORTS.md 규칙 | done | `pom.xml` jetty 8007, `docker-compose.yml` 5439, `PORTS.md` | lsof 127.0.0.1:8007 |
| FR-3 | 배치 aspect: 시작·종료 시간, 실행 서버, 성공 여부, 오류 원인 | done | `@BatchJob`, `BatchMonitorAspect`, `BatchExecutionRecorder`, `/actions/batch-monitor` | BatchMonitorAspectTest 7, 실측 SUCCESS/FAILED/ABORTED |
| FR-4 | 커스텀 exception + 사용자 메시지 + exception resolver, JSON·form 출력 | done | `ErrorCode`, `BusinessException`, `GlobalExceptionResolver`, `error/error.html` | PostApiControllerTest 7, PostControllerTest, 실측 |
| FR-5 | 사용자 접속 모니터링: 접속·종료 시간, 서버 IP, 사용자 IP·ID, 수행 시간 | done | `AccessLogFilter`, `AccessLogWriter`, `/actions/access-monitor` | AccessLogFilterTest 5, 실측 |
| FR-6 | 기본 Control Interceptor: 미로그인 → 로그인 화면 | done | `ControlInterceptor`, `LoginController`(데모) | ControlInterceptorTest 6, 실측 |
| FR-7 | 기본 설정 파일 context.property | done (needs-review: 확장자) | `context.properties`, `RootConfig` | 기동 확인 |
| FR-8 | 기본 서블릿 Filter 필요 여부 | 답변 → FR-16 으로 구현 | done | [ISSUE-006](../issues/resolved/ISSUE-006.md) |
| FR-9 | 기존 HTMLInput·Xss Filter 대응 | proposed (결정 대기) | – | ADR-010 |
| FR-10 | JSON 일 때 XSS 문제 여부 | 답변 + 실측 | – | `raw/research` XSS 절 |
| FR-11 | 웹폼 요소(input·select·checkbox) 정형화 | done | `fragments/form.html`, `FormMetadata`, `CodeService`, `/actions/sample-form` | FormMetadataTest 3, 실서버 렌더링·검증 |
| FR-12 | 형제 프로젝트 형식으로 위키 + 컴포넌트 사용법 문서 | done | `project-wiki/` | – |
| FR-13 | 그리드: 정렬·페이징, 서버 XML 로 컬럼 관리(타이틀·정렬·필드·변환 Class·넓이·수정 가능), 라이브러리 추천 | done | `grids/*.xml`, `common/grid/*`, `GridApiController`, `xiper-grid.js`, Tabulator 6.7.1 | Grid*Test 17, 브라우저 E2E |
| FR-14 | 그리드 정렬을 서버에서도 실행 | done | `sortMode="server"`(기본)/`client`, `PostMapper.xml#findGridPage` | GridServiceTest, E2E(헤더 클릭 → sort 파라미터) |
| FR-15 | 트리, 레이어 팝업, Toast, Message, Ajax loader, Progress 컴포넌트 | done | `xiper-ui.js`, `TreeNode`, `TaskProgressRegistry`, `/actions/sample-ui` | TreeNodeTest, TaskProgressRegistryTest, E2E 21항목 |
| FR-16 | CSRF·보안 헤더·Jackson HTML-safe (승인 "응") | done | `common/security/*`, `HtmlCharacterEscapes` | SecurityTest 6, E2E |
| FR-17 | 다국어 message | done | `messages(_en).properties`, `Messages`, 쿠키 언어 | I18nTest 5, E2E |
| FR-18 | 화면 JS 생성·정의·이벤트·액션을 한 스크립트에서, 컴포넌트 여러 개, 사용자 정의 컴포넌트 | done | `xiper-page.js`, `pages/*.js`, `components/file-upload.js` | E2E 4항목 |
| FR-19 | DB 접근 MyBatis 전환 (승인 "응") | done | `post/mapper/PostMapper`, `access/mapper/AccessLogMapper`, `batch/mapper/BatchExecutionMapper`, `resources/mapper/*.xml`, `RootConfig#sqlSessionFactory` | MapperXmlTest 4, 실서버 curl, E2E |
| FR-20 | 보안에 위배되지 않는 한도에서 메시지·설정·서버 환경 조회 UI | done | `/actions/system-info`, `system/*` | SystemInfoTest 4, E2E 3 |
| FR-21 | context.properties 암호화 | done | `common/crypto/*`, `@PropertySource(factory)` | ConfigCryptoTest 4, 실측 (키 없음 기동 실패·키 있음 정상) |
| FR-22 | URL `contextroot/actions/{서비스ID}/…` 통일, 서비스 ID 로 권한 제어 (권한은 정의만, 화면 단위 서비스, API 는 서비스 아래 /api) | done | `common/service/*`, `common/service/*`, 모든 컨트롤러 `@ServiceId`, `XiperUI.url` | ServiceRuleTest 4, GridApiControllerTest, E2E 35 |
| FR-23 | Oracle 12c 옵션 (기본 PostgreSQL, 소스만) | needs-review | `common/config/DbType`, `common/sql/GeneratedKey`, `db/oracle/*.sql`, `resources/mapper/*.xml`, pom 프로필 `oracle` | DbTypeTest 4, MapperXmlTest 5, PostgreSQL E2E 35. Oracle 실서버 미검증 |
| FR-24 | 패키지 `xiper`(시스템) / 업무 / 계층, 화면 스크립트 `xiper-*`·`Xiper*` | done | `com.example.xiper.*` ([code-map](../architecture/code-map.md)), `static/js/xiper-*.js`, `static/css/xiper-ui.css` | mvn test 98, E2E 35 |
| FR-25 | 패키지 참조 규칙을 테스트로 강제 | done | `src/test/.../ArchitectureTest`, `system/controller/SystemWebConfigurer` | ArchitectureTest 5, 위반 코드로 실패 확인 |
| FR-26 | 첨부 파일 표(순번·파일명·사이즈): 업로드·목록·순서 변경·개별 삭제·다운로드, 확장자 아이콘 | done | `common/file/*`, `components/attachment.js`, `fragments/attachment.html`, `PostAttachmentOwner` ([attachment](../components/attachment.md)) | AttachmentServiceTest 6, E2E 40 |
| FR-27 | 첨부 조회·추가·순서 변경·삭제를 업무 권한과 연동, 다른 화면에서 같은 파일 사용 | done | `AttachmentOwner#allows`·`storeId` ([attachment](../components/attachment.md)) | AttachmentServiceTest 8, AttachmentApiControllerTest 1, E2E 41 |
| FR-28 | HTTP Client·SFTP Wrapper 클래스 | done | `common/http/*`, `common/sftp/*` ([external](../components/external.md)) | HttpApiClientTest 8, SftpClientTest 7 (내장 서버) |
| FR-29 | FTP Wrapper 클래스 (FTPS 포함) | done | `common/ftp/*` ([external](../components/external.md)) | FtpClientTest 9 (내장 서버) |
| FR-30 | 배치 실행 이력에 클래스명·메서드명 | done | `BatchMonitorAspect`, `BatchExecution#methodText`, `batch/monitor.html` ([batch-job](../components/batch-job.md)) | BatchMonitorAspectTest 7, DbTypeTest 4, 임시 DB 실측. Oracle 미실행 |
| FR-31 | 자동완성: 사용자 검색, 다른 대상에도 적용, 결과 항목 정의 가능 | done | `common/autocomplete/*`, `components/autocomplete.js`, `user/*` ([autocomplete](../components/autocomplete.md)) | AutocompleteApiControllerTest 5, E2E 45. Oracle 미실행 |
