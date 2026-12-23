# Spring MVC 6.2.19 게시판 샘플

Spring Boot 없이 **순수 Spring MVC 6.2.19 + Java Config** 로 만든 게시판(CRUD·검색·페이징) 예제.
로그인 체크 인터셉터, 공통 예외 처리(JSON/화면), 배치 모니터링(AOP), 사용자 접속 모니터링(Filter),
공통 폼 컴포넌트, **그리드(서버 XML 정의·서버 정렬/페이징)**, **UI 컴포넌트(toast·메시지·레이어 팝업·로딩·진행률·트리)** 를 포함한다.

> 개발자 문서(컴포넌트 사용법·새 화면 만들기·ADR·이슈)는 위키: [`project-wiki/wiki/index.md`](project-wiki/wiki/index.md)

| 항목 | 선택 |
|---|---|
| Java | 17 (`maven.compiler.release=17`) |
| Web | Spring MVC 6.2.19, Servlet 6.0 (`web.xml` 없음, `WebAppInitializer`) |
| View | Thymeleaf 3.1 (`thymeleaf-spring6`) |
| DB 접근 | MyBatis 3.5.19 + mybatis-spring 3.0.6 + HikariCP (`resources/mapper/*.xml`) |
| DB | PostgreSQL 16 (Docker, 기본) / Oracle 12c (옵션, `-Poracle`) |
| 검증 | Bean Validation (Hibernate Validator 8) |
| JSON | Jackson 2.20 |
| AOP | AspectJ (`@Aspect`, Spring AOP 프록시) |
| 그리드 | Tabulator 6.7.1 (MIT, `static/vendor` 포함) + 서버 XML 컬럼 정의 |
| UI | `xiper-ui.js` (무의존, `<dialog>` 기반) |
| 화면 스크립트 | `xiper-page.js` — 정의·생성·이벤트·액션 한 파일 (`js/pages/*.js`) |
| 보안·다국어 | CSRF 토큰, CSP(nonce)·보안 헤더, SameSite 쿠키 / messages ko·en, `?lang=` |
| 실행 | `mvn jetty:run` (Jetty 12 ee10) / WAR 로 Tomcat 10.1+ 배포 가능 |

## 포트 (`../PORTS.md` 등록)

| 용도 | 주소 |
|---|---|
| 웹 (화면) | http://127.0.0.1:8007 |
| PostgreSQL | 127.0.0.1:5439 (db/user/password = `board`) |

둘 다 `127.0.0.1` 에만 바인딩한다.

## 실행

```sh
docker compose up -d          # PostgreSQL 기동
mvn jetty:run                 # http://127.0.0.1:8007
```

처음 기동할 때 `db/schema.sql` 로 테이블(post, batch_execution, access_log, attachment, app_user)을 만들고, 비어 있으면 샘플 글 23건과 샘플 사용자 13명을 넣는다.
모든 화면은 로그인이 필요하다. `/login` 에서 아무 사용자 ID 로 로그인한다 (데모: 비밀번호 없음).

### Oracle 12c 로 실행 (옵션)

기본은 PostgreSQL 이다. DB 종류는 `db.url` 로 정해지고, Oracle 드라이버는 `-Poracle` 일 때만 들어간다.

```sh
# 1) DBA 가 PDB 에 계정 생성 (한 번): src/main/resources/db/oracle/create-user.sql
# 2) 실행 — 비밀번호는 명령행에 남지 않게 환경 변수로
export DB_PASSWORD=...
mvn jetty:run -Poracle "-Ddb.url=jdbc:oracle:thin:@//호스트:1521/PDB서비스명" -Ddb.username=board
mvn package -Poracle          # Oracle 드라이버가 든 WAR (접속 정보는 DB_URL 등 환경 변수)
```

처음 기동하면 그 계정에 테이블 3개와 샘플 글을 만든다. 원하지 않으면 `-Ddb.init.enabled=false`.
**실제 Oracle 에서는 아직 실행해 보지 않았다** (단위 테스트까지만 확인).

### 설정 파일: `src/main/resources/context.properties`

기본 설정 파일이다 (`RootConfig` 의 `@PropertySource`). 같은 키의 시스템 속성(`-Ddb.url=...`)이나
환경 변수(`DB_URL=...`, 점 → 밑줄 대문자)가 있으면 그 값이 우선한다.

| 키 | 기본값 | 설명 |
|---|---|---|
| `db.url` / `db.username` / `db.password` | 127.0.0.1:5439 / board / board | DB 접속 |
| `server.name` / `server.ip` | (비움 → 자동) | 배치·접속 로그에 남는 서버 이름/IP |
| `error.include-detail` | `true` | 오류 응답에 개발용 상세(detail) 포함. **운영 false** |
| `batch.*.cron` | 아래 표 | 배치 스케줄 (초 분 시 일 월 요일) |
| `batch.external-sync.fail-rate` | `0.3` | 실패 데모 배치의 실패 확률 |
| `access-log.exclude-paths` | `/css/**,/favicon.ico` | 접속 로그 제외 경로 |
| `access-log.trust-forwarded-for` | `false` | 프록시 뒤일 때만 true (X-Forwarded-For 사용) |
| `batch.history.retention-days` / `access-log.retention-days` | 30 / 30 | 이력 보관 기간 |

배치를 빨리 확인하려면 스케줄을 실행 시 덮어쓴다:

```sh
mvn jetty:run "-Dbatch.post-statistics.cron=*/15 * * * * *" "-Dbatch.external-sync.cron=5/10 * * * * *"
```

```sh
mvn test                      # 단위·MockMvc 테스트 142개 (DB 불필요)
mvn package                   # target/board.war
```

## 구조

```
com.example.xiper                 시스템
├── post                          게시글: controller / service / mapper / domain / exception
├── access                        접속 모니터링: controller / service / mapper / domain / filter
├── batch                         배치 모니터링: controller / service / mapper / domain
├── system                        시스템 정보: controller / service
├── user                          사용자: service / mapper / domain (자동완성 검색 대상)
├── login                         로그인: controller
├── sample                        견본 화면: controller / domain
└── common                        업무가 아닌 공통
    ├── config                    WebAppInitializer, RootConfig, BatchConfig, WebConfig, DbType
    ├── exception, error          ErrorCode·BusinessException / GlobalExceptionResolver·ErrorResponse
    ├── file                      첨부 파일 (API·서비스·저장소, 업무는 AttachmentOwner 구현)
    ├── autocomplete              자동완성 (업무는 AutocompleteSource 구현)
    ├── http, sftp, ftp           외부 연동 (HttpApiClient / SftpClient / FtpClient)
    ├── grid, grid.format         그리드 (XML 정의·서비스·API) / 출력 변환 Class
    ├── security, interceptor     CSRF·보안 헤더 / 로그인 체크(ControlInterceptor)
    ├── service                   @ServiceId, URL 규칙 검사, ServiceAuthorizer
    ├── batch                     @BatchJob (작업 자체는 각 업무의 service 에)
    ├── paging, form, code, i18n  PageResult / FormMetadata / 공통코드 / 다국어
    └── crypto, json, sql, task, tree, web
```

패키지는 `com.example.xiper.{업무}.{계층}` 이다. `common` 은 업무 코드를 참조하지 않는다 (`ArchitectureTest` 가 검사). 리소스(Mapper XML·템플릿)는 업무별로 나누지 않았다.

컨텍스트는 두 개로 나뉜다. Root 컨텍스트(`RootConfig`)는 Service·Mapper·배치·접속 로그를,
Servlet 컨텍스트(`WebConfig`)는 Controller·ViewResolver·인터셉터·예외 리졸버를 담는다.

## 로그인 체크 인터셉터 (`ControlInterceptor`)

`/login`, `/css/**`, `/favicon.ico` 를 뺀 모든 요청에 적용된다 (`WebConfig#addInterceptors`).

| 요청 | 미로그인 시 |
|---|---|
| 화면 (GET) | `302 /login?redirect=원래주소` → 로그인 후 원래 화면으로 |
| form 전송 (POST 등) | `302 /login?redirect=/actions/post` |
| API·AJAX (`/api/**`, `@RestController`, `X-Requested-With`, `Accept: json`) | `401` JSON `LOGIN_REQUIRED` |

`redirect` 값은 사이트 내부 경로만 허용한다 (`//evil.com`, `https://...` 등은 `/actions/post` 로 대체 → 오픈 리다이렉트 방지).
실제 인증은 Spring Security 등으로 바꾸고 세션 키 `loginUser` 만 맞추면 인터셉터·접속 로그는 그대로 쓸 수 있다.

## 예외 처리 (`GlobalExceptionResolver`)

업무 오류는 `ErrorCode` 에 코드·상태·사용자 메시지를 정의하고 `BusinessException`(또는 하위 클래스)으로 던진다.

```java
throw new BusinessException(ErrorCode.POST_NOT_FOUND, "post id=" + id + " 없음");   // detail 은 로그·개발용
```

리졸버는 컨트롤러의 `@ExceptionHandler` 다음, Spring 기본 처리 이전에 동작하며 요청 종류에 맞게 출력한다.

- **JSON**: `@RestController`/`@ResponseBody`, `/api/**`, AJAX, `Accept: application/json`
  ```json
  {"status":404,"code":"POST_NOT_FOUND","message":"요청하신 게시글을 찾을 수 없습니다. ...",
   "path":"/actions/post/api/posts/99","traceId":"8a443c10a2ce","timestamp":"2026-12-22T17:37:20+09:00",
   "detail":"post id=99 없음","fieldErrors":[{"field":"title","rejectedValue":"","message":"제목을 입력하세요."}]}
  ```
- **화면(form 액션)**: `error/error.html` — 사용자 메시지, 오류 코드, 추적 ID, (개발 시) 상세. form 전송 실패면
  "입력 화면으로 돌아가기" 버튼 (브라우저 뒤로 가기라 입력값 유지)

처리하는 예외: `BusinessException`, 검증 실패(`@Valid`), 파라미터 형식 오류, 깨진 JSON, 405(Allow 헤더), 415, 404, 그 외 500(사용자에게는 일반 메시지).
로그: 4xx 는 WARN 한 줄, 5xx 는 ERROR + 스택. 금지어("광고", "도박", "스팸") 규칙으로 직접 확인할 수 있다.

## 배치 모니터링 (`/actions/batch-monitor`)

`@BatchJob` 을 붙인 메서드를 `BatchMonitorAspect` 가 감싸 `batch_execution` 에 기록한다.

```java
@BatchJob(name = "post-statistics", description = "게시글 통계 집계")
@Scheduled(cron = "${batch.post-statistics.cron}")
public String run() { ... return "게시글 23건 ..."; }   // 반환값 = 실행 결과
```

| 기록 | 내용 |
|---|---|
| 시작/종료 시간, 소요 ms | 시작 시 RUNNING 으로 넣고 종료 시 갱신 (실행 중인 배치도 보임) |
| 클래스·메서드 | 실행한 클래스(패키지 포함)와 메서드 |
| 실행 서버 | 서버 이름, IP, PID, 스레드 |
| 성공 여부 | SUCCESS / FAILED / ABORTED(실행 중 서버 종료 → 재기동 시 정리) |
| 오류 원인 | cause 체인 한 줄 (`IllegalStateException: ... ← ConnectException: ...`) + 스택(8000자) |

- 기록은 REQUIRES_NEW 트랜잭션이라 배치가 롤백돼도 실패 기록은 남고, 기록 저장이 실패해도 배치는 계속 돈다.
- 예외는 기록 후 그대로 다시 던진다.

| 샘플 배치 | 기본 스케줄 |
|---|---|
| `post-statistics` 게시글 통계 | 5분마다 |
| `external-sync-demo` 외부 연동 (30% 확률 실패 데모) | 10분마다 |
| `batch-history-cleanup` 배치 이력 정리 | 매일 03:00 |
| `access-log-cleanup` 접속 로그 정리 | 매일 03:10 |

## 사용자 접속 모니터링 (`/actions/access-monitor`)

`AccessLogFilter`(Root 컨텍스트 빈, `DelegatingFilterProxy`)가 모든 요청을 `access_log` 에 기록한다.
저장은 비동기라 응답 시간에 영향이 없다.

- 기록: 시작·종료 시간, 수행 시간(ms), 서버 이름·IP·포트, 사용자 IP, 사용자 ID, 세션 ID, 메서드·URL·쿼리,
  핸들러 패턴(`/actions/post/{id}`), 상태 코드, 오류 코드, User-Agent, 추적 ID
- 화면: 기간별 요약(요청·사용자·IP·세션 수, 평균/p95/최대 수행 시간, 4xx/5xx),
  세션별 접속 시간(첫 요청)·종료 시간(마지막 요청), URL별 수행 시간, 조건 검색(사용자·IP·URL·상태·최소 ms·추적 ID)
- **추적 ID**: 요청마다 하나 만들어 서버 로그(`[%X{traceId}]`), 오류 응답, 접속 로그에 같이 남긴다.
  사용자가 오류 화면의 추적 ID 를 알려 주면 바로 해당 요청과 로그를 찾을 수 있다.

## 그리드 (`/actions/post-grid`)

컬럼을 `src/main/resources/grids/{id}.xml` 에서 관리하고 화면은 `/actions/{서비스ID}/api/grids/{id}/meta` 로 받아 그린다.
정렬(`sortMode="server"` 기본)·페이징은 서버, 출력 변환은 서버의 `GridFormatter` 구현 클래스, 수정 가능 컬럼은 더블클릭 → PATCH.

```xml
<grid id="posts" title="게시글" provider="postGridProvider" sortMode="server" defaultSort="id desc"
      formClass="com.example.xiper.post.domain.PostForm">
    <column field="title" title="제목" minWidth="240" sortable="true" editable="true"/>
    <column field="createdAt" title="작성일" width="170" sortable="true"
            formatter="com.example.xiper.common.grid.format.DateTimeFormatter">
        <param name="pattern" value="yyyy-MM-dd HH:mm"/>
    </column>
</grid>
```
정렬 필드는 XML 화이트리스트만 SQL 에 들어가고, 잘못된 정의는 기동 시 실패한다.
자세히: [`project-wiki/wiki/components/grid.md`](project-wiki/wiki/components/grid.md)

## UI 컴포넌트 (`/actions/sample-ui`)

```js
XiperUI.toast('저장되었습니다.');
if (await XiperUI.confirm('삭제할까요?', { danger: true })) { await XiperUI.ajax('DELETE', '/actions/post/api/posts/3'); }
const post = await XiperUI.popup({ title: '게시글 선택', url: '/actions/sample-ui/popup/posts' }).result;
XiperUI.pollProgress(XiperUI.progress(el), '/actions/sample-ui/api/tasks/' + id);
XiperUI.tree(el, { url: '/actions/sample-ui/api/tree', checkable: true, onSelect: n => … });
```
자세히: [`project-wiki/wiki/components/ui.md`](project-wiki/wiki/components/ui.md)

## 첨부 파일
순번·파일명(확장자 아이콘)·사이즈 표에서 업로드, 순서 변경, 개별 삭제, 다운로드. 게시글 상세·수정 화면에 적용되어 있다.
```html
<div th:replace="~{fragments/attachment :: box(refId=${post.id}, readonly=false)}"></div>
```
업무는 `AttachmentOwner`(이 사용자가 조회·추가·순서 변경·삭제할 수 있는지)만 구현한다. 파일은 `file.upload-dir`(기본 `data/files`)에 저장하고, 개수·크기·확장자 제한은 `context.properties` 의 `file.*`.
자세히: [`project-wiki/wiki/components/attachment.md`](project-wiki/wiki/components/attachment.md)

## 자동완성
검색해서 고르는 입력칸. 지금 검색 대상은 사용자(`users`), 목록에 보일 항목은 `data-columns` 로 화면마다 정한다. 견본: `/actions/sample-ui`.
```html
<div data-component="autocomplete" data-name="owner" data-source="users" data-columns="userName,deptName" data-field="ownerId"></div>
```
다른 대상은 `AutocompleteSource` 구현 하나로 추가한다. 자세히: [`project-wiki/wiki/components/autocomplete.md`](project-wiki/wiki/components/autocomplete.md)

## 외부 연동 (HTTP · SFTP · FTP)
접속 정보는 `context.properties` 의 `http.{이름}.*`, `sftp.{이름}.*`, `ftp.{이름}.*`, 코드는 `HttpApiClients`·`SftpClients`·`FtpClients` 를 주입받아 이름으로 꺼낸다.
```java
Order order = httpClients.get("partner").get("/orders/{id}", Order.class, id);
sftpClients.get("bank").upload(Path.of("/data/a.csv"), "/in/a.csv");
ftpClients.get("card").upload(Path.of("/data/a.csv"), "/in/a.csv");     // FTPS 가 기본, 일반 FTP 는 security=none
```
자세히: [`project-wiki/wiki/components/external.md`](project-wiki/wiki/components/external.md)

## 화면 스크립트 (`XiperPage`)
화면 JS 는 `static/js/pages/{화면}.js` 한 파일에 정의 → 생성 → 이벤트 → 액션. 템플릿 `<body data-page="화면">`.
```js
XiperPage.define('posts-grid', {
    elements: { status: '#postGridStatus' },
    events: { 'rowClick @posts': 'showSelected', 'click #btnSave': 'save' },   // DOM·컴포넌트 이벤트 한 표
    actions: { showSelected(row) { this.el.status.textContent = row.title; }, async save() { /* 잠금·오류 창 자동 */ } }
});
```
컴포넌트: `<div data-component="grid|tree|progress|사용자정의" data-name="…">`, 사용자 정의는 `XiperPage.component()`.
인라인 `<script>`·`onclick` 은 CSP 로 차단된다. 위키 `components/page-script.md`.

## 보안 · 다국어
- form 은 `th:action` → `_csrf` hidden 자동, JS 는 `XiperUI.ajax` → `X-CSRF-TOKEN` 자동. 없으면 403
- 문구는 `messages.properties`(ko) / `messages_en.properties`, `?lang=en`. 위키 `components/security.md`, `components/i18n.md`

## URL 규칙 (`{contextRoot}/actions/{서비스ID}/...`)
`actions` 다음 칸 = 서비스 ID (= 화면 하나). 화면의 JSON 은 `/actions/{서비스ID}/api/...`. 권한·접속 로그·로그 MDC 의 단위.
```java
@Controller @ServiceId("member") @RequestMapping("/actions/member")      // 어긋나면 기동 실패 (ServiceRegistry)
```
권한은 `ServiceAuthorizer` 인터페이스 (기본: 로그인하면 허용) — 구현해서 교체. JS 주소는 `XiperUI.url('/api/...')`.
서비스 목록은 시스템 정보 "서비스" 탭. 위키 `components/service-url.md`.

## 데이터 접근 (MyBatis)
`@Mapper` 인터페이스 + `src/main/resources/mapper/{이름}Mapper.xml`. 값은 `#{}` 만, `@Param` 필수, LIKE 는 `SqlLike`. 위키 `components/mybatis.md`.

## 시스템 정보 (`/actions/system-info`, 관리자)
서버 환경·설정(실제 값·출처)·메시지(번역 누락)·공통코드·그리드·SQL 목록. 비밀 값은 `******`, 환경 변수·시스템 속성 전체는 보이지 않음.
`admin.user-ids`, `sysinfo.enabled` (실제 인증 전 운영 false). 위키 `components/system-info.md`.

## 설정 암호화
```sh
export BOARD_CONFIG_KEY='마스터 비밀번호'
java -cp target/classes com.example.xiper.common.crypto.ConfigCrypto encrypt   # 값 입력 → ENC(v1:…)
```
`context.properties` 에 `db.password=ENC(v1:…)`. 키 없이 기동하면 실패. 위키 `components/config-encryption.md`.

## 테스트

```sh
mvn test                                   # 142 tests (DB 불필요)
node e2e/ui-e2e.mjs "$PWD/e2e/profile"     # 브라우저 E2E 45항목 (서버·DB 실행 중, 헤드리스 Chrome)
```

## URL

| 메서드 | URL | 기능 |
|---|---|---|
| GET | `/actions/post?page=1&keyword=` | 목록, 제목·내용 검색, 페이지당 10건 |
| GET | `/actions/post/new` | 글쓰기 폼 |
| POST | `/actions/post` | 등록 |
| GET | `/actions/post/{id}` | 상세 (조회수 +1) |
| GET | `/actions/post/{id}/edit` | 수정 폼 |
| PUT | `/actions/post/{id}` | 수정 (HTML form + `_method=put`) |
| DELETE | `/actions/post/{id}` | 삭제 (HTML form + `_method=delete`) |
| GET/POST | `/login`, POST `/logout` | 로그인/로그아웃 (데모) |
| GET | `/actions/batch-monitor` | 배치 모니터링 |
| GET | `/actions/access-monitor` | 사용자 접속 모니터링 |
| GET/POST/PUT/DELETE | `/actions/post/api/posts[/{id}]` | 게시판 JSON API |
| GET | `/actions/post-grid` | 그리드 견본 |
| GET, PATCH | `/actions/{서비스ID}/api/grids/{id}/meta`, `/data`, `/rows/{key}` | 그리드 API |
| GET, POST, PUT, DELETE | `/actions/{서비스ID}/api/files/{refId}[/order, /{id}]` | 첨부 파일 API |
| GET/POST | `/actions/sample-form` | 폼 컴포넌트 견본 |
| GET | `/actions/sample-ui` | UI 컴포넌트 견본 |

## 참고

- `@PathVariable`·`@RequestParam` 이름 추론을 위해 컴파일 옵션 `-parameters` 를 켰다 (Spring 6.1부터 필요).
- 세션 ID 는 쿠키로만 관리한다 (`;jsessionid=` URL 재작성 끔). 플래시 메시지가 세션을 쓰기 때문이다.
- 검색어의 `%`, `_` 는 이스케이프해서 입력한 글자 그대로 찾는다.
- Thymeleaf 템플릿 캐시는 개발용으로 꺼 두었다 (`WebConfig#templateResolver`).
