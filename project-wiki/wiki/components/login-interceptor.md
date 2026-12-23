# 로그인 체크 인터셉터 (ControlInterceptor)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [exception.md](exception.md), [access-log.md](access-log.md), [../architecture/decisions.md](../architecture/decisions.md) ADR-008

## 요약
컨트롤러 실행 전에 세션의 로그인 사용자(`loginUser`)를 확인한다. 없으면 화면 요청은 로그인 화면으로 보내고
(로그인 후 원래 화면으로 복귀), API·AJAX 요청은 401 JSON 으로 응답한다.

## 동작

| 요청 | 미로그인 시 결과 |
|---|---|
| 화면 GET `/actions/post?page=2` | `302 /login?redirect=%2Fposts%3Fpage%3D2` |
| form 전송 POST/PUT/DELETE | `302 /login?redirect=%2Fposts` (POST 는 다시 보낼 수 없으므로 목록으로) |
| API·AJAX (`/api/**`, `@RestController`, `X-Requested-With`, `Accept: json`) | `401` `{"code":"LOGIN_REQUIRED","message":"로그인이 필요합니다.",...}` |
| `/login`, `/css/**`, `/favicon.ico` | 검사 안 함 |

로그인 성공 → `redirect` 파라미터 주소로 이동. `ControlInterceptor.safeRedirect` 가 사이트 내부 경로만 허용한다:
`//evil.com`, `/\evil.com`, `https://…`, `/login…`, 제어문자 → `/actions/post`.

## 공개 화면 추가 (로그인 없이 열기)
`WebConfig#addInterceptors` 의 제외 목록에 추가한다.

```java
registry.addInterceptor(new ControlInterceptor())
        .addPathPatterns("/**")
        .excludePathPatterns(ControlInterceptor.LOGIN_PATH, "/css/**", "/favicon.ico",
                             "/notice/**");   // ← 공개 화면
```
- 제외 목록에서 `/login` 을 빼면 로그인 화면으로 무한 리다이렉트된다.
- 정적 리소스 경로(`/css/**`, 이후 `/js/**`, `/images/**`)도 반드시 제외.

## 컨트롤러에서 로그인 사용자 쓰기
```java
@GetMapping("/my")
public String my(@SessionAttribute(RequestContext.LOGIN_USER) String userId, Model model) { ... }
```
템플릿: `${session.loginUser}` (헤더 `fragments/common :: header` 가 이미 표시).

## 데모 로그인 (LoginController)
- 비밀번호 없이 사용자 ID(영문·숫자·`._@-`, 50자)만 받는다. **샘플 전용.**
- 로그인 시 `request.changeSessionId()` 로 세션 ID 교체 (세션 고정 공격 방지).
- 로그아웃 `POST /logout` → 세션 무효화 → `/login`.

## 실제 인증으로 바꿀 때
Spring Security 등으로 로그인을 바꾸더라도 세션 키 `RequestContext.LOGIN_USER` 에 사용자 ID 를 넣으면
인터셉터·접속 로그·헤더 표시는 그대로 동작한다. Security 로 접근 제어까지 옮기면 이 인터셉터는 제거한다 (roadmap).

## 주의
- Interceptor 는 DispatcherServlet 안에서 동작한다. 이 프로젝트는 정적 리소스도 Spring(ResourceHandler)이 서빙하므로
  범위 밖 요청은 없다. 다른 서블릿을 추가하면 그 서블릿에는 적용되지 않는다.
- 로그인 체크를 Filter 로 옮기지 않는다 — Filter 는 핸들러 종류를 몰라 JSON/화면 구분을 못 한다 (ADR-008).
- CSRF 방어가 아직 없다 ([ISSUE-006](../issues/resolved/ISSUE-006.md)).

## 구현 위치 / 테스트
- `common/interceptor/ControlInterceptor.java`, 등록 `WebConfig#addInterceptors`
- `login/controller/LoginController.java`, `templates/login.html`
- 테스트: `ControlInterceptorTest` (리다이렉트·401·AJAX·통과·복귀·오픈 리다이렉트 6개)
