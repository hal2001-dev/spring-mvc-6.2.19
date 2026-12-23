# URL 규칙 · 서비스 ID · 권한 연결점

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../api/endpoints.md](../api/endpoints.md), [login-interceptor.md](login-interceptor.md), [grid.md](grid.md), [ui.md](ui.md), [system-info.md](system-info.md), ADR-021

## 요약
모든 업무 주소는 **`{contextRoot}/actions/{서비스ID}/...`**. `actions` 다음 칸이 **서비스 ID** 이고 권한·로그·통계의 단위다.
**서비스 = 화면 하나** — 그 화면의 팝업·JSON 도 같은 서비스 ID 아래 (`/actions/{서비스ID}/api/...`).
권한 판단은 **`ServiceAuthorizer` 인터페이스만 정의**되어 있다 (기본 = 로그인하면 허용). 실제 권한은 이 인터페이스를 구현해 교체한다.

```
/actions/post                 게시판 목록            서비스 post
/actions/post/23/edit         게시판 수정 폼          서비스 post
/actions/post/api/posts/23    게시판 화면의 JSON      서비스 post
/actions/post-grid            게시글 그리드           서비스 post-grid
/actions/post-grid/api/grids/posts/data   그리드 데이터 (공통 API, 화면의 서비스 ID 아래)
```
서비스가 아닌 주소: `/`(→ /actions/post), `/login`, `/logout`, `/api/csrf`, 정적 파일(`/css /js /vendor`).

## 빠른 시작 — 새 화면 = 새 서비스
```java
@Controller
@ServiceId("member")                       // 서비스 ID (소문자로 시작, 소문자·숫자·하이픈)
@RequestMapping("/actions/member")         // 반드시 /actions/{서비스ID}
public class MemberController {
    @GetMapping            public String list() { … }            // /actions/member
    @GetMapping("/{id}")   public String detail(…) { … }         // /actions/member/7
    @GetMapping("/popup/dept") public String deptPopup() { … }   // 이 화면의 팝업도 같은 서비스
}

@RestController
@ServiceId("member")
@RequestMapping("/actions/member/api")     // 이 화면의 JSON
public class MemberApiController { … }
```
```properties
# messages.properties / messages_en.properties — 서비스 이름 (시스템 정보·로그 화면)
service.member=회원 관리
```
템플릿은 `@{/actions/member/...}`, 화면 JS 는 **`XiperUI.url('/api/...')`** (지금 화면의 서비스 ID 자동, contextRoot 포함).

## 자동으로 되는 것
| 단계 | 담당 | 동작 |
|---|---|---|
| 기동 | `common/service/ServiceRegistry` | `@ServiceId` 컨트롤러에서 서비스 목록 수집 + **규칙 검사 → 어기면 기동 실패** (아래) |
| 요청 | `ControlInterceptor` | 로그인 확인 (화면 → 로그인 화면, API → 401) |
| 요청 | `common/service/ServiceInterceptor` (`/actions/**`) | 서비스 ID 읽기 → 등록 안 된 ID 404 → 요청 속성 `RequestContext.SERVICE_ID`·로그 MDC `serviceId` → `ServiceAuthorizer` → false 면 403 `ACCESS_DENIED` |
| 화면 | `ServiceInterceptor#postHandle` | 모델 `serviceId` → 공통 head `<meta name="service-id">`, `<meta name="context-path">` → `XiperUI.url()` |
| 기록 | `AccessLogFilter` | 접속 로그 `service_id` 컬럼 (접속 모니터링에서 서비스로 검색) |
| 로그 | `logback.xml` | `[traceId] [serviceId]` |
| JSON 판단 | `ServicePaths.isApi` | `/actions/{서비스ID}/api/…`, `/api/…` → 오류도 JSON |

### 기동 시 검사 (어기면 기동 실패, 위반 목록을 한 번에 보여 줌)
- `@ServiceId("x")` 컨트롤러의 모든 주소는 `/actions/x` 또는 `/actions/x/…`
- `/actions/…` 주소를 가진 컨트롤러에는 `@ServiceId` 필수
- 서비스 ID 형식 `[a-z][a-z0-9-]{0,49}`
- 공통 컨트롤러 `@ServiceId(ServiceId.FROM_PATH)` 는 `/actions/{serviceId}/…`

## 권한 구현 (직접 구현할 자리)
```java
public interface ServiceAuthorizer {
    boolean canAccess(ServiceRequest request);
}
// ServiceRequest(userId, serviceId, method, path, api)  +  readOnly() = GET/HEAD
```
- 기본 구현 `common/service/LoggedInServiceAuthorizer` (로그인하면 전부 허용) 를 **지우거나 고쳐서** 빈을 하나만 둔다
- Root 컨텍스트 빈이라 Mapper·Service 주입 가능 (예: 사용자 역할 ↔ 서비스 ID 테이블). **요청마다 호출 → 조회 결과 캐시**
- 화면 단위 권한이 기본. 같은 화면 안에서 조회·변경을 나누려면 `request.readOnly()` 사용 가능
- 메뉴 노출도 같은 판단을 쓰려면 템플릿에서 빈 호출 (예: `@serviceAuthorizer...`) — 지금 메뉴는 고정 (system-info 만 관리자에게)
- 시스템 정보의 관리자 검사(`AdminInterceptor`, `admin.user-ids`)는 별도. 권한을 구현하면 이 검사를 `ServiceAuthorizer` 로 합쳐도 된다

## 공통 API (여러 화면이 함께 쓰는 것)
그리드 API 는 `@ServiceId(FROM_PATH)` — `/actions/{serviceId}/api/grids/{gridId}/…`.
**그리드 XML 의 `service` 속성과 주소의 서비스 ID 가 같아야** 열린다 (아니면 `GRID_NOT_FOUND` 404) — 다른 서비스 권한으로 남의 그리드 데이터를 받지 못하게.
```xml
<grid id="posts" service="post-grid" provider="postGridProvider" …>
```
`xiper-grid.js` 는 `XiperUI.url('/api/grids/' + id)` — 그리드를 둔 화면의 서비스 ID 를 자동으로 쓴다.

## JS 주소 만들기
| 함수 | 결과 |
|---|---|
| `XiperUI.url('/api/tasks')` | `/ctx/actions/{지금 서비스}/api/tasks` |
| `XiperUI.url('/23', 'post')` | `/ctx/actions/post/23` (다른 서비스 — 그 서비스 권한 필요) |
| `XiperUI.contextUrl('/login')` | `/ctx/login` (서비스 아닌 주소) |
| `XiperUI.serviceId()` | 지금 화면의 서비스 ID |
화면 JS 에 `'/actions/…'` 문자열을 직접 쓰지 않는다 — contextRoot 가 `/` 가 아닌 서버에서도 동작하게.

## 주의
- 서비스 ID 를 바꾸면 주소·권한 데이터·접속 로그 통계가 모두 바뀐다 → **한 번 정하면 바꾸지 않는다**
- 화면을 나누면 서비스도 나눈다 (권한 단위). 한 화면 안의 탭·팝업은 같은 서비스
- 다른 서비스의 API 를 부르면 그 서비스 권한으로 판단된다 (`XiperUI.url(…, 'post')`)
- 예전 주소(`/posts`, `/api/posts` …)는 404 (리다이렉트 없음)

## 구현 위치 / 테스트
- `common/service/{ServiceId,ServiceAuthorizer,ServiceRequest,LoggedInServiceAuthorizer,ServicePaths}`, `common/service/{ServiceRegistry,ServiceInterceptor}`, `common/config/WebConfig#addInterceptors`, `xiper-ui.js` (`url`/`contextUrl`/`serviceId`), `fragments/common.html` (meta)
- `common.service.ServiceRuleTest` 4 (주소 해석, 규칙 준수 → 목록, 위반 4종 → 기동 실패 메시지, 인터셉터 404/403/요청 속성·권한 재료), `GridApiControllerTest` (다른 서비스 주소 → GRID_NOT_FOUND), E2E 35 (전 화면 /actions 주소)
