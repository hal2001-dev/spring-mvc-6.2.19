# Log

**상태**: active
**마지막 업데이트**: 2026-12-23

작업 기록 (최신이 위). 형식: 날짜 — 무엇을 / 왜 / 검증 / 관련 문서.

## 2026-12-23 — 자동완성 (FR-31)
- 요청: 자동완성, 우선 사용자 검색, 다른 대상에도 적용, 결과 항목은 정의 가능 — [components/autocomplete.md](components/autocomplete.md), ADR-027
- 사용자 테이블이 없어 `app_user` 와 샘플 13명 추가. 로그인은 바꾸지 않음
- mvn test 142, E2E 45 통과 (임시 PostgreSQL). Oracle 은 스크립트 비교 테스트만

## 2026-12-23 — 배치 실행 이력에 클래스·메서드 (FR-30)
- 요청: 이력에서 어느 클래스·메서드인지 보이게 → `batch_execution.class_name`·`method_name`, 화면은 배치 이름 아래 — [components/batch-job.md](components/batch-job.md)
- mvn test 137 통과. 예전 스키마의 임시 PostgreSQL 로 기동해 컬럼 자동 추가·성공/실패 기록·화면 확인. Oracle 은 미실행, E2E 안 돌림
- 정정: 아래 FTP 요청의 상대 서버는 기존 코드(J2SSH)를 보니 21번 포트의 SFTP → `SftpClient` 대상. `ssh-keygen` 예전 버전용 지문 조회 명령 추가

## 2026-12-23 — FTP·FTPS 연동 클래스 (FR-29)
- 요청: 상대가 21번 포트(FTP)를 써서 FTP Wrapper — [components/external.md](components/external.md), ADR-026
- 없는 폴더의 목록을 "빈 목록, 성공" 으로 답하는 서버가 있어 비어 있으면 폴더가 있는지 다시 확인
- mvn test 137 통과 (E2E 는 화면 변경이 없어 안 돌림). 실제 외부 시스템 연결은 안 해 봄

## 2026-12-23 — HTTP·SFTP 연동 클래스 (FR-28)
- 요청: SFTP, HTTP Client Wrapper — [components/external.md](components/external.md), ADR-025
- JSch 는 경로의 `*` 를 여러 파일로 풀어 삭제할 수 있어 와일드카드를 막음
- mvn test 128, E2E 41 통과. 실제 외부 시스템 연결은 안 해 봄

## 2026-12-23 — 첨부 권한 연동 (FR-27)
- 질문: 첨부 조회·삭제를 글 권한과 연동하고 다른 곳에서도 쓰려면 → `AttachmentOwner` 에 사용자·동작 전달, `storeId()` 추가, 허용된 버튼만 표시 — [components/attachment.md](components/attachment.md)
- 게시글 규칙은 그대로 (로그인한 누구나). 작성자 규칙은 글에 등록 사용자 ID 가 생긴 뒤
- mvn test 113, E2E 41 통과 (PostgreSQL)

## 2026-12-23 — 첨부 파일 (FR-26)
- 공통 첨부 API·컴포넌트 추가, 게시글에 적용 — [components/attachment.md](components/attachment.md), ADR-024
- 50MB 초과 요청이 컨테이너 오류 화면/500 으로 나가던 원인: `HiddenHttpMethodFilter`·언어 인터셉터의 `getParameter` 가 본문을 먼저 해석 → 업로드는 건너뛰게 해서 413 JSON
- mvn test 110, E2E 40 통과 (PostgreSQL). Oracle 은 스크립트 비교 테스트만

## 2026-12-23 — 패키지 참조 규칙 테스트 (FR-25)
- 요청: 업무 간 참조 규칙을 테스트로 강제
- 발견: import 만 보고 "지켜짐" 이라 판단했으나 `WebConfig` 가 전체 클래스 이름으로 `system` 의 `AdminAccess`·`AdminInterceptor` 를 참조 (공통 → 업무, 순환). 예외를 두지 않고 `SystemWebConfigurer` 로 등록 이동
- 검증: 복사본에 위반 코드를 넣어 규칙 5개가 각각 실패하는 것 확인. mvn test 103, E2E 35 PASS, 시스템 정보 접근 관리자 200 / 일반 403 / 미로그인 302

## 2026-12-23 — 패키지 업무별 재구성, 화면 스크립트 이름 변경 (FR-24)
- 요청: `com.example.board` → `xiper`(시스템) / 업무 / controller·mapper·service, `board-*.js` → `xiper-*.js`, 전역 객체·CSS 도 변경, README·위키 반영
- 방식: 업무 6개 + `common` (ADR-023). 리소스는 위치 유지, 안의 클래스 이름만 변경. log·changelog·issues·기존 ADR 은 기록이라 예전 이름 유지
- 검증: mvn test 98, PostgreSQL 실서버 E2E 35 PASS (패키지·파일명·전역 객체 변경마다 실행), 화면 7개 200, 통계 배치 SUCCESS

## 2026-12-23 — Oracle 12c 옵션 (FR-23)
- 요청: Oracle 12c 버전을 옵션으로, DB 설치 없이 소스만, 기본은 PostgreSQL
- 방식: Mapper 를 복제하지 않고 공용 SQL 로 통일, DDL·샘플 데이터만 DB 별 (ADR-022)
- 실패·수정: 스크립트 구분자 `"\n/"` 는 Spring 이 끝에 `/` 를 덧붙여 마지막에 `/` 만 있는 문장이 실행됨 → `/` 로 변경 (DbTypeTest 가 발견). mock Statement 의 `getUpdateCount()` 0 → 무한 반복, -1 로 지정
- 검증: mvn test 98 (기본·`-Poracle`), PostgreSQL 실서버 curl + E2E 35 PASS. **Oracle 실서버 실행은 하지 않음**

## 2026-12-22 — URL 규칙 /actions/{서비스ID} (FR-22)
- 요청: actions 다음을 서비스 ID 로 인식·권한 제어, 통일. 질문 → 답: 권한은 정의만(구현은 직접), 화면 단위 서비스, API 는 서비스 아래 /api
- 방식: 컨트롤러에 전체 경로 + `@ServiceId`, `ServiceRegistry` 가 기동 시 검사 (ADR-021). 공통 그리드 API 는 FROM_PATH + XML service 확인
- 실패·수정: E2E 주소 일괄 치환이 두 번 겹쳐 `/api/actions/post-grid/rows` 같은 주소가 생김 → 수정, 그 실패로 게시글 23 작성자가 "그리드수정" 으로 남아 원복. 문서는 단일 패스 정규식으로 치환 (log·changelog·issues 는 기록이라 유지)
- 검증: 실서버 curl (/ → /actions/post, 미로그인 302/401, 전 화면 200, 다른 서비스 그리드 404 GRID_NOT_FOUND, 없는 서비스 404, 예전 주소 404, 비관리자 system-info 403, access_log.service_id 기록, 로그 [serviceId]), mvn test 93, E2E 35 PASS — [components/service-url.md](components/service-url.md)

## 2026-12-22 — MyBatis 전환 · 시스템 정보 화면 · 설정 암호화 (FR-19 ~ 21)
- MyBatis: "현재 mybatis 사용?" → JdbcClient 라고 답하고 전환 제안 → 승인. mybatis-spring 4.x 는 Spring 7 용이라 3.0.6 (Spring 6.2.19 검증 조합) 선택
  - Repository 3개 → Mapper + XML, 서비스 시그니처 유지. `ServerInfo` 는 getter 가 없어 값을 풀어 전달
  - 검증: 실서버 curl (검색 `%`/`_` 이스케이프, 등록 RETURNING, 수정·삭제·404, 그리드 단일·다중 정렬·잘못된 정렬 400, PATCH, 배치·접속 필터, 19:00 배치 기록), E2E 32 PASS, MapperXmlTest (쉼표 앞 공백 차이만 있었음)
  - SQL DEBUG 로그에 사용자 ID·IP 바인딩 값이 찍혀 logback 을 Mapper 로거 + AccessLogMapper INFO 로 정리
- 시스템 정보: 허용 목록·가리기·관리자·끄기 (ADR-019). 화면이 실제 번역 누락 2건(code.INTEREST.JAVA/SPRING) 발견 → 추가. HikariCP 버전은 MANIFEST 에 없어 pom.properties 로
  - E2E: 관리자 재로그인 시 `form` 첫 번째가 로그아웃 폼이라 실패 → `form[action="/login"]` 으로 수정. SQL 개수 기대값 오류(25 → 24) 수정
- 설정 암호화: AES-256-GCM + PBKDF2, `@PropertySource(factory)` (ADR-020)
  - 실측: db.password 를 ENC 로 바꿔 키 없이 기동 → 실패 메시지(키 이름·환경 변수 안내), 키 넣고 기동 → DB 정상·화면 `******`·암호화됨·로그에 ENC 없음 → 평문으로 원복, 임시 키 삭제
- 최종: mvn test 88, E2E 35 PASS — [components/mybatis.md](components/mybatis.md), [components/system-info.md](components/system-info.md), [components/config-encryption.md](components/config-encryption.md)

## 2026-12-22 — 화면 스크립트 틀 BoardPage (FR-18)
- 요청: 화면 JS 의 생성·정의·이벤트·액션을 한 스크립트에서 관리, 컴포넌트 여러 개, 사용자 정의 컴포넌트
- 설명 먼저 요청 → 구조·대안(Stimulus·Alpine·htmx·Vue) 설명 후 승인 → `board-page.js`, 견본 4개 화면 인라인 스크립트 제거
- 검증: E2E 32항목 PASS (범위 분리·정의 간 이벤트·사용자 정의 컴포넌트·버튼 잠금·그리드 rowClick, CSP 위반 0), mvn test 76 — [components/page-script.md](components/page-script.md), ADR-017

## 2026-12-22 — 보안(CSRF·헤더) + 다국어 (FR-16, 17)
- CSRF·보안 헤더·Jackson HTML-safe 승인("응") → Filter·Interceptor 방식 (ISSUE-006 해결, ADR-015)
- 다국어 요청 → messages ko/en, 쿠키 언어, 검증·오류·공통코드·그리드·JS (ADR-016)
- 검증: SecurityTest 6, I18nTest 5, E2E (403·영어 화면·검증 메시지·CSP) — [components/security.md](components/security.md), [components/i18n.md](components/i18n.md)

## 2026-12-22 — UI 컴포넌트 (FR-15)
- 트리, 레이어 팝업, Toast, Message, Ajax loader, Progress 요청 → `board-ui.js`(무의존) + `board-ui.css`, 모든 화면 head 에 로드
- 서버: `TreeNode`(build/lazy), `TaskProgressRegistry`, 견본 `/samples/ui` + 팝업 조각
- 브라우저 E2E 에서 트리 체크박스 preventDefault 문제 수정
- 검증: TreeNodeTest·TaskProgressRegistryTest, E2E — [components/ui.md](components/ui.md), ADR-014

## 2026-12-22 — 그리드 서버 정렬 (FR-14)
- "그리드의 sort 는 서버에서도 실행 가능하게" → XML `sortMode="server|client"` (기본 server), `PostRepository#findGridPage`, 동점 시 `id DESC` 보조 정렬
- 검증: GridServiceTest, E2E (헤더 클릭 → `sort=author,asc` 요청) — ADR-013

## 2026-12-22 — 그리드 (FR-13)
- 라이브러리 비교 후 Tabulator 6.7.1 선정, `static/vendor` 에 포함
- `grids/grid.xsd` + `posts.xml`, 로더(XXE 차단·규칙 검사), GridService(정렬 화이트리스트·출력 변환·수정 화이트리스트), 공통 API, `board-grid.js`
- 버그 2건 발견·수정: ISSUE-007(sort 쉼표 분리, curl 로 발견), ISSUE-008(Tabulator URL 생성기 미호출, E2E 로 발견)
- 정의 검사가 posts.xml 의 link+editable 충돌을 잡음 → 링크를 번호 컬럼으로
- 검증: 단위 테스트 +19, curl(메타·정렬·오류·PATCH 6종), E2E — [components/grid.md](components/grid.md)

## 2026-12-22 — 위키 작성 (FR-12)
- 형제 프로젝트(apt-map·cains-note) 위키 형식으로 `project-wiki/` 작성, eGovFrame3.8.1·springboot-4.1.1 비교 정리
- 컴포넌트 사용법 중심 (components/*), 새 화면 따라하기, ADR, 이슈 정리 — [index.md](index.md)

## 2026-12-22 — 폼 컴포넌트 (FR-11)
- `fragments/form.html` 조각 6종 + FormMetadata + CodeService, 견본 `/samples/form`
- ISSUE-004(조각 이름=태그명), ISSUE-005(제한식) 해결 — [components/form.md](components/form.md)

## 2026-12-22 — Filter·XSS 질의 (FR-8 ~ 10)
- 기본 Filter 필요성, 기존 HTMLInput/Xss Filter, JSON 안전성 답변 + 실측. CSRF·보안 헤더·Jackson HTML-safe 제안 → 결정 대기 (ADR-010, ISSUE-006)

## 2026-12-22 — 기반 구축 (FR-1 ~ 7)
- 게시판 CRUD·API, 포트 8007/5439 (PORTS.md 등록), 배치 Aspect, 예외 리졸버(JSON/화면), 접속 로그, 로그인 Interceptor, context.properties
- ISSUE-001 ~ 003 해결
