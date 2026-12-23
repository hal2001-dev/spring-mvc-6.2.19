# ISSUE-001: 리다이렉트 URL 에 ;jsessionid 노출

**상태**: resolved · **등록/해결**: 2026-12-22

## 증상
글 등록 후 `302 → /posts/24;jsessionid=node01…`. URL 에 세션 ID 가 보이고 공유·로그로 새어 나갈 수 있음.
## 원인 분석
플래시 메시지가 세션을 만들었는데 브라우저가 아직 쿠키를 보내지 않아, 컨테이너가 URL 재작성으로 세션을 전달.
## 해결 방법
`WebAppInitializer#onStartup` 에서 `servletContext.setSessionTrackingModes(EnumSet.of(SessionTrackingMode.COOKIE))`.
## 재발 방지
세션 추적은 쿠키 전용이 기본. 검증: 재기동 후 리다이렉트 URL 에 jsessionid 없음.
