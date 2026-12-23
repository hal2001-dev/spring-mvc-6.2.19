# 보안 — CSRF · 보안 헤더(CSP) · 세션 쿠키 · JSON escape

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [exception.md](exception.md), [page-script.md](page-script.md), [login-interceptor.md](login-interceptor.md), ADR-010, ADR-015

## 요약
Spring Security 없이 필요한 것만 직접 구성했다 (ISSUE-006 해결). 개발자가 할 일은 거의 없다 — **규칙 3개만 지키면 된다**:
1. form 은 `th:action` 으로 (토큰 자동), JS 호출은 `XiperUI.ajax` (토큰 자동)
2. 템플릿에 `onclick`·인라인 `<script>` 금지 → 화면 스크립트는 `/js/pages/*.js` ([page-script.md](page-script.md))
3. 출력은 `th:text` / `textContent` (escape)

| 방어 | 구현 | 막는 것 |
|---|---|---|
| CSRF 토큰 | `common/security/CsrfInterceptor`, `CsrfToken`, `CsrfRequestDataValueProcessor` | 다른 사이트가 로그인한 사용자 브라우저로 저장·삭제·로그인 요청 위조 |
| 세션 쿠키 `HttpOnly; SameSite=Lax` | `WebAppInitializer#onStartup` | JS 로 세션 쿠키 읽기(XSS 시 탈취), 다른 사이트발 POST 에 쿠키 동봉 |
| CSP (nonce) | `common/security/SecurityHeaderFilter` | XSS 로 끼어든 `<script>`·`onerror=` 실행 |
| `X-Content-Type-Options: nosniff` | 〃 | JSON 을 HTML/스크립트로 추측 실행 |
| `X-Frame-Options: DENY`, `frame-ancestors 'none'` | 〃 | 클릭재킹 (iframe 으로 감싸기) |
| `Referrer-Policy: strict-origin-when-cross-origin` | 〃 | 외부 링크로 주소의 경로·검색어 유출 |
| `Cache-Control: no-store` (정적 파일 제외) | 〃 | 로그아웃 후 뒤로 가기로 개인 화면 노출 |
| JSON `< > & '` → `\u003c` | `common/json/HtmlCharacterEscapes` (WebConfig ObjectMapper) | JSON 이 HTML 로 해석·삽입될 때 태그화 (값은 그대로) |

## CSRF

### 동작
- 세션마다 토큰 하나 (32바이트 난수). 상태를 바꾸는 요청(**POST·PUT·PATCH·DELETE**)은 헤더 `X-CSRF-TOKEN` 또는 파라미터 `_csrf` 가 같아야 한다
- 틀리면 **403 `CSRF_INVALID`** — 리졸버가 화면/JSON 으로 응답 ("보안 확인 값이 맞지 않습니다. 화면을 새로 고친 뒤…")
- **로그인 요청도 검사** (로그인 CSRF 방지). 인터셉터 순서: 언어 → CSRF → 로그인 체크
- 정적 파일(`/css /js /vendor`)은 검사·세션 생성 없음

### 화면 form — 할 일 없음
`th:action` 이 있는 POST form 에 `<input type="hidden" name="_csrf">` 가 **자동으로** 들어간다
(Spring `RequestDataValueProcessor` → `CsrfRequestDataValueProcessor`, 빈 이름 `requestDataValueProcessor` 고정).
GET form(검색)에는 넣지 않는다 (토큰이 주소·로그·Referer 로 새지 않게).
> `th:action` 없이 `action="/actions/post"` 처럼 쓰면 토큰이 안 들어가 403. 반드시 `th:action`.

### JS — 할 일 없음
`fragments/common :: head` 의 `<meta name="csrf-token">` 값을 `XiperUI.request/ajax` 와 그리드가 헤더로 보낸다.
직접 `fetch` 를 쓴다면: `headers: { 'X-CSRF-TOKEN': XiperUI.csrfToken() }`.

### API 클라이언트 (curl·테스트 도구)
```sh
curl -c c.txt -b c.txt http://127.0.0.1:8007/login | grep -o 'name="_csrf" value="[^"]*"'   # 로그인 form 토큰
curl -c c.txt -b c.txt -X POST http://127.0.0.1:8007/login -d userId=hong --data-urlencode "_csrf=$TOKEN"
TOKEN=$(curl -s -b c.txt http://127.0.0.1:8007/api/csrf | jq -r .token)                        # 로그인 후
curl -b c.txt -X POST -H "X-CSRF-TOKEN: $TOKEN" -H 'Content-Type: application/json' -d '{…}' http://127.0.0.1:8007/actions/post/api/posts
```
> 서버 간 호출(배치·외부 시스템)이 생기면 세션이 아닌 별도 인증(API 키·HMAC)으로 하고 해당 경로만 CSRF 에서 제외한다 — 세션 기반 경로를 제외 목록에 넣지 말 것.

## CSP (Content-Security-Policy)
```
default-src 'self'; script-src 'self' 'nonce-{요청마다 다름}'; style-src 'self' 'unsafe-inline';
img-src 'self' data:; font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'self';
form-action 'self'; frame-ancestors 'none'
```
- 스크립트: **이 사이트 파일** + **nonce 가 맞는 인라인** 만 실행. 인라인은 공통 head 의 다국어 문구 하나뿐
- `onclick=`·`onsubmit=` 같은 인라인 이벤트는 **실행되지 않는다** → `data-confirm`, `data-history-back` ([ui.md](ui.md)) 또는 화면 스크립트 events
- 스타일 인라인은 허용 (그리드·트리가 JS 로 style 을 바꿈. 스타일 주입 위험은 스크립트보다 낮음)
- 외부 CDN·이미지·폰트를 쓰려면 해당 지시어에 도메인 추가 (`SecurityHeaderFilter`) — 지금은 전부 self 호스팅
- 인라인 스크립트가 꼭 필요하면 `<script th:nonce="${cspNonce}">` (예외로 취급, 리뷰 필요)

검증: E2E 가 10개 화면을 열어 콘솔에 CSP 차단("Refused …")이 없는지 확인.

## 파일 업로드·다운로드
- 업로드 본문은 로그인·CSRF 헤더 검사 뒤에 해석한다. multipart 요청에서 `getParameter` 를 부르는 필터·인터셉터를 추가하지 않는다.
- 다운로드는 항상 내려받기로만 응답한다. 조회·변경 권한은 업무의 `AttachmentOwner` 가 정한다 ([attachment.md](attachment.md)).

## 운영 체크
- [ ] HTTPS 면 세션 쿠키 `setSecure(true)` (`WebAppInitializer`) + `Strict-Transport-Security` 헤더 추가
- [ ] 프록시·CDN 이 같은 헤더를 덮어쓰지 않는지 확인
- [ ] 외부 리소스를 추가하면 CSP 도메인 추가

## 출처
- `common/security/*`, `common/json/HtmlCharacterEscapes`, `common/config/WebAppInitializer`, `common/config/WebConfig`
- 테스트: `common.security.SecurityTest` 6 (토큰 없음 403, 세션 토큰 일치·불일치·다른 세션, 헤더·nonce 매 요청 변경, 정적 파일 캐시, JSON escape 값 보존, GET form 토큰 제외), E2E (403·삭제 확인·CSP 위반 0)
