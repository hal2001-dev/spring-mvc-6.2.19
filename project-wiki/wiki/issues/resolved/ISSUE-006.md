# ISSUE-006: CSRF 방어·보안 응답 헤더 없음

**상태**: resolved (2026-12-22)  · **등록**: 2026-12-22 · **우선순위**: 높음 (운영 전 필수)

## 증상
- 세션 기반 로그인인데 form 전송에 CSRF 토큰이 없다 → 다른 사이트가 로그인 사용자 브라우저로 삭제·수정·로그아웃 요청 가능.
  세션 쿠키 SameSite 미지정이라 차단 여부가 브라우저 기본값에 달림.
- 응답에 `X-Content-Type-Options`, `X-Frame-Options`, `Content-Security-Policy`, `Referrer-Policy` 없음 (JSON 응답 실측).
## 원인 분석
샘플 범위에서 Spring Security 미도입. 기존 프로젝트의 HTMLInput·Xss Filter 대체안 결정 대기 (ADR-010).
## 해결 방법 (적용, 사용자 승인 "응")
1. 세션 쿠키 `SameSite=Lax`, `HttpOnly`
2. CSRF 토큰 Filter (세션 토큰 + form hidden 자동 삽입 + AJAX 헤더)
3. 보안 헤더 Filter, 로그인 화면 외 `Cache-Control: no-store`
4. Jackson HTML-safe escape(`<` → `\u003c`) — 데이터는 그대로
→ Spring Security 없이 Filter·Interceptor 로 구현: [components/security.md](../../components/security.md), ADR-015.
## 검증
`SecurityTest` 6, E2E (토큰 없는 PATCH 403, 삭제 form hidden `_csrf`, 10개 화면 CSP 위반 0), curl (헤더·SameSite 쿠키).
## 재발 방지
운영 체크리스트([config/files.md](../../config/files.md))에 포함.
