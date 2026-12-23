# Overview

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [index.md](index.md), [features/requirements.md](features/requirements.md), [architecture/stack.md](architecture/stack.md)

## 무엇
Spring Boot 없이 **Spring MVC 6.2.19 + Java Config + WAR** 로 만든 게시판 샘플. 게시판 자체보다 그 위의 **공통 기반**이 목적이다:

| 영역 | 갖춘 것 |
|---|---|
| 화면 | Thymeleaf 폼 컴포넌트, 공통코드, **그리드(서버 XML 정의·서버 정렬/페이징·셀 수정)**, **UI 컴포넌트(toast·메시지·레이어 팝업·로딩·진행률·트리)** |
| 오류 | ErrorCode + BusinessException + 리졸버 하나로 화면/JSON 자동 분기, 사용자 메시지·추적 ID |
| 보안 | 로그인 Interceptor(오픈 리다이렉트 차단), 출력 escape, 쿠키 전용 세션 — 설정 값 암호화(ENC), 시스템 정보 화면(관리자·가림), CSRF 토큰, CSP(nonce)·보안 헤더, SameSite 세션 쿠키, JSON HTML-safe escape ([security](components/security.md)) |
| 운영 | 배치 실행 이력(@Aspect), 접속 로그(Filter·비동기), 모니터링 화면 2개, traceId 로그 연결 |
| 설정 | `context.properties` 하나, 환경 변수·`-D` 로 덮어쓰기 |

## 왜 Boot 없이
eGovFrame 같은 전통 Spring MVC 구조(Root/Servlet 컨텍스트, WAR 배포, 명시적 빈 구성)를 최신 버전으로 옮겼을 때의 기준 틀.
Boot 가 숨기는 설정(메시지 컨버터, 리졸버 순서, 정적 리소스, 검증기)을 코드로 드러낸다. 비교: [related-projects.md](related-projects.md).

## 현재 상태 (2026-12-23)
- 요구별 구현 상태는 [features/requirements.md](features/requirements.md) (FR-1 ~ FR-29). 최근: 첨부 파일과 권한 연동, HTTP·SFTP·FTP 연동
- `mvn test` 137 통과, 브라우저 E2E 41항목 통과 (PostgreSQL)
- Oracle 12c 는 옵션 (`-Poracle`) — 실서버 미검증
- 실행: `docker compose up -d --wait && mvn jetty:run` → http://127.0.0.1:8007

## 다음
[roadmap.md](roadmap.md) — CSRF·보안 헤더, DB 통합 테스트, 공통코드 테이블화, 다중 서버 대응(진행률·배치 잠금).
